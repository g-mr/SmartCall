"""统一日志封装：全项目日志与耗时打点都从这里出。

提供两样东西：
  * setup_logging()   —— 统一日志格式（时间/级别/模块），全中文打点；
  * LatencyAggregator —— 按 speech_id 汇总一轮对话的分段耗时，输出
    EOU、LLM、TTS 分段指标；实际端到端取 SpeechHandle 的 e2e_latency。

端到端耗时拆解（与 LiveKit Agents 指标一一对应）：
    端点判定  EOUMetrics.end_of_utterance_delay  用户停止说话 → 框架确认这轮说完
    转写等待  EOUMetrics.transcription_delay     用户停止说话 → 拿到最终转写（含在端点判定内）
    大模型    LLMMetrics.ttft                    请求 LLM → 收到第一个 token
    合成      TTSMetrics.ttfb                    送 TTS → 收到第一帧音频
    抢先生成时各阶段重叠，三项相加仅作顺序基线，不能称为真实端到端延迟。
"""

from __future__ import annotations

import asyncio
import atexit
import contextvars
import json
import logging
import os
import queue
import re
import time
from dataclasses import dataclass, field
from logging.handlers import QueueHandler, QueueListener
from pathlib import Path

from livekit.agents.metrics import AgentMetrics, EOUMetrics, LLMMetrics, TTSMetrics

# 项目统一的业务日志器，所有中文打点走它
logger = logging.getLogger("smartcall")

#: 脱敏哨兵。与 ``session_contract.reject_masked_secret`` 认定为"已脱敏占位"的写法一致，
#: 便于人眼分辨"这里被抹过"与"这里本来就是空"。
REDACTED = "<redacted>"

# 两类必须抹掉的形式（§3.4 L119：模型凭证禁止进入日志／trace／repr／异常原文，
# 且「失败日志不直接输出完整 URL、headers」）：
#   1) URL 查询串——NLS 一类厂商把 token 放在 query 上（``_ws_url`` 返回 ``?token=``）；
#   2) 裸凭证键值——Authorization/api_key 等被第三方回显（含 Bearer/Basic 前缀的值）。
_URL_QUERY_RE = re.compile(r"(wss?://\S*?)\?\S*")
_SECRET_KV_RE = re.compile(
    r"(?i)\b(authorization|token|api[-_]?key|access[-_]?token|secret|password)\b"
    r"(\s*[:=]\s*)((?:bearer|basic)\s+)?(\S+)"
)


def redact_secrets(text: object) -> str:
    """抹掉文本里的 URL 查询串与凭证键值，供**日志与异常文本出口**统一调用（§3.4 L119）。

    第三方异常的文本不受我们控制：``websockets`` 的 ``InvalidURI.__str__`` 就是
    ``f"{uri} isn't a valid URI: {msg}"``，而 ``uri`` 里正带着 NLS 的 ``?token=``；
    这类异常也各有自己的 ``__str__``，无法通用地改写其字段。故凡是要把第三方异常文本
    写进日志、或拼进上抛消息的地方，一律先过这里——日志会被 filebeat 采进 ELK，
    暴露面比上抛消息更大，不存在"只落本地日志就安全"的例外。

    保留 scheme／主机／路径与键名：排障需要知道连的是哪个网关、哪类凭证失败，
    只抹掉真正敏感的 query 与凭证值。对已脱敏文本重复调用是幂等的。
    """
    s = text if isinstance(text, str) else str(text)
    s = _URL_QUERY_RE.sub(rf"\g<1>?{REDACTED}", s)
    return _SECRET_KV_RE.sub(rf"\g<1>\g<2>\g<3>{REDACTED}", s)


# 通话记录 ID 上下文：一通电话（或一次管理接口请求）绑定一个 record_id，
# 同一 async 上下文里产生的所有日志（含框架内部日志）都会带上它，
# 排查问题时用 record_id 就能把管理端 → agent → 回调整条链路的日志串起来。
record_id_var: contextvars.ContextVar[str] = contextvars.ContextVar("record_id", default="-")


def bind_record_id(record_id: str) -> None:
    """把当前 async 上下文（及其派生任务）的日志都打上该记录 ID。"""
    record_id_var.set(record_id)


class _RecordIdFilter(logging.Filter):
    """给每条 LogRecord 注入 record_id 字段（供格式串 %(record_id)s 使用）。"""

    def filter(self, record: logging.LogRecord) -> bool:
        record.record_id = record_id_var.get()
        return True


_record_id_filter = _RecordIdFilter()

# 全量日志写入器（每进程一个，setup_logging 可重复调用）
_file_listener: QueueListener | None = None

# LogRecord 自带字段集合，用于剥出 livekit.agents 通过 extra= 附带的上下文
_RECORD_BUILTINS = set(vars(logging.makeLogRecord({}))) | {"asctime", "message", "record_id"}


class _ExtraFormatter(logging.Formatter):
    """标准格式之外，把 extra= 附带的字段以 JSON 形式追加到行尾。

    livekit.agents 内部大量关键信息（job_id、报错细节、指标）都放在
    extra 里，普通 Formatter 会整行丢掉，导致“日志看着正常但啥也没说”。
    """

    def format(self, record: logging.LogRecord) -> str:
        base = super().format(record)
        extras = {
            k: v
            for k, v in record.__dict__.items()
            if k not in _RECORD_BUILTINS and not k.startswith("_")
        }
        if extras:
            try:
                base += " | " + json.dumps(extras, ensure_ascii=False, default=str)
            except Exception:  # extra 里塞了没法序列化的对象也不能影响日志本身
                base += f" | extras={extras!r}"
        return base


def setup_logging(level: int | None = None, *, console: bool | None = None) -> None:
    """初始化日志，可重复调用（worker 主进程、prewarm、每个 entrypoint 各一次）。

    分两路输出：
      * 控制台：默认 INFO（LOG_CONSOLE_LEVEL 可调），保持可读；
      * 文件 logs/agent_*.log：DEBUG 全量，含 livekit.agents 内部日志、
        extra 字段、警告（warnings 模块）与异常堆栈，用于排查框架内部问题。

    console=False 表示不主动建控制台 handler（livekit cli 稍后会自己装）。
    """
    global _file_listener
    root = logging.getLogger()
    if level is None:
        level = getattr(logging, os.getenv("LOG_CONSOLE_LEVEL", "INFO").upper(), logging.INFO)

    # 0) 先把级别抬到 DEBUG，让文件拿到全量；控制台靠 handler 级别过滤。
    #    livekit cli 会把 root/框架 logger 压回 INFO（start 模式），这里显式抬开。
    root.setLevel(logging.DEBUG)
    for name in ("livekit.agents", "livekit.plugins", "smartcall"):
        logging.getLogger(name).setLevel(logging.DEBUG)
    # warnings.warn(...)（deprecation、asyncio 警告等）也进日志
    logging.captureWarnings(True)

    # 1) DEBUG 全量落盘。Docker 的挂载目录写入较慢时，文件 I/O 不占用音频事件循环。
    if _file_listener is None:
        log_dir = Path(os.getenv("LOG_DIR", "logs"))
        log_dir.mkdir(parents=True, exist_ok=True)
        fpath = log_dir / f"agent_{time.strftime('%Y%m%d_%H%M%S')}_pid{os.getpid()}.log"
        fh = logging.FileHandler(fpath, encoding="utf-8")
        fh.setLevel(logging.DEBUG)
        fh.setFormatter(_ExtraFormatter(**_FMT_KWARGS))
        records = queue.SimpleQueue()
        handler = QueueHandler(records)
        handler.setLevel(logging.DEBUG)
        handler.addFilter(_record_id_filter)
        _file_listener = QueueListener(records, fh)
        _file_listener.start()
        atexit.register(fh.close)
        atexit.register(_file_listener.stop)
        root.addHandler(handler)
        logger.info("【日志】全量日志（DEBUG+extra）落盘：%s", fpath)

    # 2) 控制台 handler：cli 装过就复用（只压级别，不动它的格式），没有就自建
    stream_handlers = [
        h
        for h in root.handlers
        if isinstance(h, logging.StreamHandler) and not isinstance(h, logging.FileHandler)
    ]
    if stream_handlers:
        for h in stream_handlers:
            h.setLevel(level)
            h.addFilter(_record_id_filter)
    elif console is not False:
        handler = logging.StreamHandler()
        handler.setLevel(level)
        handler.setFormatter(_ExtraFormatter(**_FMT_KWARGS))
        handler.addFilter(_record_id_filter)
        root.addHandler(handler)


_FMT_KWARGS = dict(
    fmt="%(asctime)s.%(msecs)03d %(levelname)s [%(name)s] [rid:%(record_id)s] %(message)s",
    datefmt="%H:%M:%S",
)


def start_loop_watchdog(
    *, interval: float = 0.1, warn_ms: float = 250.0
) -> asyncio.Task[None]:
    """事件循环卡顿监视：验证“启动阶段卡线程导致 ASR 不工作”类问题。

    原理：sleep(interval) 的实际耗时显著超出预期，说明同一事件循环里有
    同步任务（模型加载、编码、阻塞 IO）霸占线程，期间音频帧无法消费。
    在 entrypoint 里启动，挂断时随任务取消即可。
    """

    async def _watch() -> None:
        while True:
            t0 = time.perf_counter()
            await asyncio.sleep(interval)
            lag_ms = (time.perf_counter() - t0 - interval) * 1000.0
            if lag_ms >= warn_ms:
                logger.warning(
                    "【卡顿】事件循环停滞 %.0fms（同进程有同步任务霸占线程，"
                    "期间 ASR/音频帧处理全部停摆）",
                    lag_ms,
                )

    return asyncio.create_task(_watch(), name="loop_watchdog")


class StageTimer:
    """通用耗时打点：t = StageTimer("xx耗时"); ...; t.done() 输出中文日志。"""

    def __init__(self, label: str, *, log: logging.Logger = logger) -> None:
        self._label = label
        self._log = log
        self._t0 = time.perf_counter()

    def elapsed_ms(self) -> float:
        return (time.perf_counter() - self._t0) * 1000.0

    def done(self, extra: str = "") -> float:
        ms = self.elapsed_ms()
        suffix = f"（{extra}）" if extra else ""
        self._log.info("【耗时】%s：%.0fms%s", self._label, ms, suffix)
        return ms


@dataclass
class _TurnLatency:
    """一轮对话（speech_id）的分段耗时。"""

    eou_delay: float | None = None  # 端点判定（用户说完 → 确认转弯结束）
    transcription_delay: float | None = None  # 转写等待
    llm_ttft: float | None = None  # LLM 首 token
    tts_ttfb: float | None = None  # TTS 首帧音频
    reported: bool = False
    created_at: float = field(default_factory=time.time)

    def complete(self) -> bool:
        return (
            self.eou_delay is not None
            and self.llm_ttft is not None
            and self.tts_ttfb is not None
        )


class LatencyAggregator:
    """按 speech_id 汇总 EOU/LLM/TTS 指标，保留抢先生成下的阶段重叠含义。

    用法：
        agg = LatencyAggregator()
        session.on("metrics_collected", lambda ev: agg.feed(ev.metrics))
    """

    def __init__(self, *, log: logging.Logger = logger) -> None:
        self._log = log
        self._turns: dict[str, _TurnLatency] = {}

    def feed(self, m: AgentMetrics) -> None:
        if isinstance(m, EOUMetrics):
            t = self._turn(m.speech_id)
            if m.end_of_utterance_delay <= 0 and m.transcription_delay <= 0:
                self._log.warning(
                    "【耗时】端点时间锚点缺失：SDK返回0ms不代表零等待；请查看最终转写→端点提交/首帧放行 speech_id=%s",
                    m.speech_id,
                )
                self._gc()
                return
            t.eou_delay = m.end_of_utterance_delay
            t.transcription_delay = m.transcription_delay
            self._log.info(
                "【耗时】端点判定：%.0fms（转写 %.0fms，轮次钩子 %.0fms）speech_id=%s",
                m.end_of_utterance_delay * 1000,
                m.transcription_delay * 1000,
                m.on_user_turn_completed_delay * 1000,
                m.speech_id,
            )
        elif isinstance(m, LLMMetrics):
            t = self._turn(m.speech_id)
            if m.ttft < 0:
                # 未出首 token 就被取消：抢先生成的候选被作废，计入成本但不计入延迟
                self._log.info("【耗时】LLM 未出首token即取消 speech_id=%s", m.speech_id)
                self._gc()
                return
            t.llm_ttft = m.ttft
            # 前缀缓存命中率决定 prefill 占首 token 的比重：命中低时该优化提示词／历史，
            # 命中高时首 token 主要是网络与排队，再裁 prompt 也不会有收益。
            # 新建缓存非 0 说明本轮写入了缓存块，下一轮就该看到命中；两者都为 0
            # 而 prompt 已超过最小可缓存长度，则是厂商没接受缓存标记。
            cached = m.prompt_cached_tokens or 0
            created = m.cache_creation_tokens or 0
            hit = cached / m.prompt_tokens * 100 if m.prompt_tokens else 0.0
            self._log.info(
                "【耗时】LLM 首token：%.0fms（%d prompt + %d completion tokens，前缀缓存命中 %d/%.0f%%，"
                "新建缓存 %d，其中 reasoning=%d，%.1f tok/s）speech_id=%s",
                m.ttft * 1000,
                m.prompt_tokens,
                m.completion_tokens,
                cached,
                hit,
                created,
                m.reasoning_tokens,
                m.tokens_per_second,
                m.speech_id,
            )
        elif isinstance(m, TTSMetrics):
            # ttfb 为 -1 表示这次合成被取消、没出过声，不参与统计
            if m.ttfb < 0:
                self._log.info("【耗时】TTS 合成未出声即取消 speech_id=%s", m.speech_id)
                self._gc()
                return
            t = self._turn(m.speech_id)
            # 一轮回复可能分多段合成，端到端耗时只看第一段的首帧
            if t.tts_ttfb is None:
                t.tts_ttfb = m.ttfb
            self._log.info(
                "【耗时】TTS 首帧音频：%.0fms（合成音频 %.1fs，连接复用=%s；本条在合成结束后汇报）speech_id=%s",
                m.ttfb * 1000,
                m.audio_duration,
                "是" if m.connection_reused else "否",
                m.speech_id,
            )
        else:
            return

        self._maybe_report(m.speech_id)
        self._gc()

    def _turn(self, speech_id: str | None) -> _TurnLatency:
        key = speech_id or "unknown"
        if key not in self._turns:
            self._turns[key] = _TurnLatency()
        return self._turns[key]

    def _maybe_report(self, speech_id: str | None) -> None:
        key = speech_id or "unknown"
        t = self._turns.get(key)
        if t is None or t.reported or not t.complete():
            return
        t.reported = True
        assert t.eou_delay is not None and t.llm_ttft is not None and t.tts_ttfb is not None
        total = t.eou_delay + t.llm_ttft + t.tts_ttfb
        self._log.info(
            "【阶段耗时】顺序相加 %.0fms（抢先生成会重叠，此值非实际端到端）：端点 %.0fms，LLM首token %.0fms，TTS首帧 %.0fms speech_id=%s",
            total * 1000,
            t.eou_delay * 1000,
            t.llm_ttft * 1000,
            t.tts_ttfb * 1000,
            key,
        )

    def _gc(self, max_age: float = 600.0) -> None:
        """清掉超过 10 分钟的旧记录，防止长通话内存缓慢增长。"""
        now = time.time()
        stale = [k for k, v in self._turns.items() if now - v.created_at > max_age]
        for k in stale:
            del self._turns[k]
