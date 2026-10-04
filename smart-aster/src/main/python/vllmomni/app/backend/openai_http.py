"""OpenAI 兼容 HTTP 后端：把一轮生成请求发给内网已部署的 Omni 推理服务。

模型侧（Qwen3-Omni）已在内网通过 OpenAI 兼容 HTTP 端点提供服务，本后端只负责**调用**它、
不负责部署或启动它。请求走 ``POST {base_url}/chat/completions``，``modalities=["text","audio"]``
时返回文本增量与 Base64 音频增量；``tools`` 走标准 Chat Completions Function Calling。

音频响应结构在不同框架/版本间存在差异，本实现按多种常见形态防御式解析：
``delta.audio.data`` / ``delta.audio``(字符串) / ``message.audio.data`` / 顶层 ``audio``，
并优先采用响应中携带的 ``sample_rate_hz``。

⚠ Omni 的多模态返回常把文本与音频拆成**两个 choice**（``choices[0]`` 为文本、
``choices[1]`` 为音频），因此解析必须遍历全部 choice 而非只取第一个；同时音频对象自带的
``transcript`` 与文本 choice 内容重复，按「先到的文本载体胜出」去重，否则转写会翻倍。

⚠ **自部署 vLLM-Omni 的非标准音频协议**：音频不走 ``delta.audio``，而是把整段 Base64 WAV
放进 ``choices[0].delta.content``，并用**顶层** ``modality`` 字段区分载体（``"text"`` /
``"audio"``）。若无视 ``modality`` 一律把 ``content`` 当文本，则整段 Base64 WAV（十几万字符）
会被当作文本下发（无声）并污染对话历史，导致下一轮 prompt token 撑爆 65536 上限、会话被 400
终止。故解析必须先读顶层 ``modality``；并以 ``content`` 是否以 ``UklGR``（Base64 "RIFF"）开头
作为兜底魔数识别，双保险避免音频误入文本载体。
"""

from __future__ import annotations

import asyncio
import json
import logging
import time
from typing import Any, AsyncIterator, Dict, List, Optional

import httpx

from .. import audio as audio_util
from ..config import AdapterConfig
from .base import (
    KIND_AUDIO,
    KIND_FINISH,
    KIND_TEXT,
    KIND_TOOL_ARGS,
    KIND_USAGE,
    OmniBackend,
    TurnChunk,
    TurnRequest,
    audio_content_part,
)

log = logging.getLogger("v3ws.backend.openai")


# ─────────────────────────── 思考链流式剥离 ───────────────────────────

_THINK_OPEN = "<think>"
_THINK_CLOSE = "</think>"
# 需要缓冲的最大尾部字符数：len("</think>") - 1
_THINK_MAX_BUF = len(_THINK_CLOSE) - 1

# Base64("RIFF") 的固定前缀：任何以 "RIFF" 开头的字节流（WAV 容器）Base64 后必以 "UklGR" 起始
# （前 5 个 Base64 字符仅由 "RIFF" 四字节决定，与后续 size/data 无关），用作音频载体的魔数兜底识别
_B64_RIFF_PREFIX = "UklGR"


def _looks_like_b64(text: str) -> bool:
    """启发式判定长字符串是否更像 Base64 音频续帧而非正常文本

    仅用于诊断告警，不影响分流决策。短字符串（<200）直接返回 False，
    避免将正常回复误报；采样前 200 字统计 Base64 字符集占比，>98% 即判定为可疑。
    """
    if not text or len(text) < 200:
        return False
    sample = text[:200]
    b64_chars = sum(1 for c in sample if c.isalnum() or c in "+/=")
    return b64_chars / len(sample) > 0.98

# vLLM-Omni CustomVoice 透传：合成语言固定为中文，随每轮请求始终下发
_ADDITIONAL_INFO_LANGUAGE = "zh"


class _ThinkStripper:
    """流式剥离 ``<think>...</think>`` 思考链块。

    Qwen3-Omni 默认开启思考链（``enable_thinking=true``），模型回复与 ASR 转写
    均可能携带 ``<think>...</think>`` 块。这些内容不应下发给 Java 侧：

    * 污染对话历史（下一轮 prefill 会带上整段英文推理）；
    * 用户侧文本出现乱码般的推理过程；
    * ASR 转写膨胀导致超时（实测 875 字思考链 vs 10 字有效转写）。

    本剥离器在 SSE 增量层面逐帧过滤，正确处理跨帧的标签边界
    （如 ``<thi`` 在帧 N、``nk>`` 在帧 N+1）。

    优先级：``adapter.yaml`` 的 ``extra_body.chat_template_kwargs.enable_thinking=false``
    是主修复（让模型不产出思考链）；本剥离器是兜底（模型侧未生效时仍能保证下游干净）。
    """

    __slots__ = ("_in_think", "_buf")

    def __init__(self) -> None:
        self._in_think = False
        self._buf = ""

    def feed(self, text: str) -> str:
        """处理一个文本增量，返回应下发的纯文本（可能为空字符串）"""
        if not text:
            return ""
        self._buf += text
        out: list = []
        while self._buf:
            if self._in_think:
                idx = self._buf.find(_THINK_CLOSE)
                if idx >= 0:
                    # 找到闭合标签：丢弃标签前的思考内容，继续处理标签后的文本
                    self._buf = self._buf[idx + len(_THINK_CLOSE):]
                    self._in_think = False
                else:
                    # 未找到闭合标签：保留可能是标签前缀的尾部，丢弃其余
                    keep = self._partial_suffix(self._buf, _THINK_CLOSE)
                    self._buf = self._buf[len(self._buf) - keep:] if keep else ""
                    break
            else:
                idx = self._buf.find(_THINK_OPEN)
                if idx >= 0:
                    # 找到开启标签：输出标签前的正常文本，进入思考态
                    out.append(self._buf[:idx])
                    self._buf = self._buf[idx + len(_THINK_OPEN):]
                    self._in_think = True
                else:
                    # 未找到开启标签：保留可能是标签前缀的尾部，输出其余
                    keep = self._partial_suffix(self._buf, _THINK_OPEN)
                    if keep:
                        out.append(self._buf[:len(self._buf) - keep])
                        self._buf = self._buf[len(self._buf) - keep:]
                    else:
                        out.append(self._buf)
                        self._buf = ""
                    break
        return "".join(out)

    def flush(self) -> str:
        """流结束时冲刷缓冲区：思考态内丢弃，正常态输出剩余"""
        if self._in_think:
            self._buf = ""
            return ""
        out = self._buf
        self._buf = ""
        return out

    @staticmethod
    def _partial_suffix(buf: str, tag: str) -> int:
        """返回 buf 尾部与 tag 前缀匹配的最大长度（不含完整 tag 本身）"""
        max_len = min(len(buf), len(tag) - 1)
        for length in range(max_len, 0, -1):
            if buf.endswith(tag[:length]):
                return length
        return 0


class _StreamState:
    """单次流式请求的解析上下文

    后端实例被全部会话共享，任何跨 SSE 帧的状态都必须挂在请求级对象上，
    不能放进 ``self``，否则并发轮次之间会互相污染。
    """

    __slots__ = (
        "text_len", "text_source", "tool_calls", "finish_reason", "think_stripper",
        "source_rate",
        # ── 音频通道诊断（临时排查偶发音频异常用，稳定后可移除）──
        "audio_chunks", "audio_bytes", "audio_rates", "audio_odd_chunks",
        "modality_missing_frames", "modality_mismatch_frames", "b64_decode_failures",
        "multi_choice_frames", "text_looks_like_b64_frames",
    )

    def __init__(self, source_rate: Optional[int] = None) -> None:
        self.text_len = 0        # 已产出的文本字数（日志用，剥离思考链后）
        self.text_source = ""    # 胜出的文本载体: content / transcript，另一种一律丢弃
        self.tool_calls = 0      # 携带 call_id 的增量数（每个工具调用只在首帧带 id）
        self.finish_reason = ""  # 多 choice 场景下只取首个终因，避免被后到的 choice 覆盖
        self.think_stripper = _ThinkStripper()  # 流式思考链剥离器（兜底）
        # 本轮已检测到的上游音频源采样率：首帧带 RIFF 头时写入，续帧（无头裸 PCM）继承之，
        # 保证同一轮所有音频块用同一源率重采样，避免「首帧正确、续帧变调变速」。
        # 由后端级缓存 self._detected_source_rate 播种，跨轮次延续。
        self.source_rate = source_rate
        # 音频诊断字段
        self.audio_chunks = 0                 # 本轮产出的音频块数
        self.audio_bytes = 0                  # 本轮 PCM 总字节
        self.audio_rates: set = set()         # 出现过的采样率（>1 个即意味着混拼）
        self.audio_odd_chunks = 0             # 奇数字节长度的音频块（会造成采样点错位）
        self.modality_missing_frames = 0      # 顶层 modality 缺失的 SSE 帧数
        self.modality_mismatch_frames = 0     # 仅靠魔数兜底命中的帧（modality 漏发）
        self.b64_decode_failures = 0          # Base64 解码失败次数
        self.multi_choice_frames = 0          # 单帧包含 >1 个 choice 的 SSE 帧数
        self.text_looks_like_b64_frames = 0   # 已开音频后又出现的、疑似 Base64 续帧的文本帧


class BackendError(RuntimeError):
    """推理后端调用失败（会话层据此下发 error 事件并以 failed 收尾响应）"""

    def __init__(self, message: str, status_code: Optional[int] = None) -> None:
        super().__init__(message)
        self.status_code = status_code


class OpenAiHttpBackend(OmniBackend):
    """OpenAI 兼容 Chat Completions 流式后端"""

    name = "openai_http"

    def __init__(self, cfg: AdapterConfig) -> None:
        self._backend = cfg.backend
        self._model_cfg = cfg.model
        base_url = self._backend.base_url.rstrip("/")
        self._url = base_url + (self._backend.endpoint if self._backend.endpoint.startswith("/") else "/" + self._backend.endpoint)
        timeout = httpx.Timeout(self._backend.timeout_s, connect=self._backend.connect_timeout_s, read=self._backend.timeout_s)
        limits = httpx.Limits(
            max_connections=max(self._backend.max_concurrent_requests * 2, 16),
            max_keepalive_connections=max(self._backend.max_concurrent_requests, 8),
            keepalive_expiry=60.0,
        )
        headers = {"Authorization": f"Bearer {self._backend.api_key or 'EMPTY'}", "Content-Type": "application/json"}
        self._client = httpx.AsyncClient(base_url=base_url, timeout=timeout, limits=limits, headers=headers)
        # 后端级并发闸门：保护 GPU，超出的会话请求在此排队而非打爆推理服务
        self._semaphore = asyncio.Semaphore(max(1, self._backend.max_concurrent_requests))
        # 上游音频的真实源采样率缓存（从首帧 WAV 头检测得到，跨轮次/会话复用）。
        # vLLM-Omni 流式只在首帧带 RIFF 头，续帧是无头裸 PCM；续帧据此继承真实源率，
        # 避免一律按 output_sample_rate 兜底而漏掉重采样（听感「低沉缓慢」的根因）。
        # 同一后端只对接一个模型、源率恒定，故进程级缓存安全；每次遇到带头帧即刷新，自愈。
        self._detected_source_rate: Optional[int] = None
        log.info("[v3ws] OpenAI 兼容后端就绪: url=%s, model=%s, 并发上限=%d",
                 self._url, self._model_cfg.default_model, self._backend.max_concurrent_requests)

    # ─────────────────────────── 流式生成 ───────────────────────────

    async def stream_turn(self, request: TurnRequest) -> AsyncIterator[TurnChunk]:
        payload = self._build_payload(request, stream=True)
        started = time.perf_counter()
        first_audio_at: Optional[float] = None
        last_audio_at: Optional[float] = None
        audio_bytes = 0
        # ── 上游产音频节奏诊断（佐证“模型产音频慢于实时 → 播放断流补静音”）──
        #   audio_seq: 本轮到达的音频块序号；audio_gaps: 相邻音频块的到达间隔(ms)。
        #   采样点在 SSE 到达处（生产者侧、消费者节流之前），故间隔反映的是**模型真实产出节奏**，
        #   与适配层节流/Java 投喂无关——「块间隔 >> 单块音频时长」即模型侧断流的铁证。
        audio_seq = 0
        audio_gaps: List[float] = []
        # 用后端级缓存的源率播种本轮：即便本轮首帧头缺失/被拆分，续帧也能沿用上次检测到的真实源率
        state = _StreamState(source_rate=self._detected_source_rate)
        async with self._semaphore:
            try:
                async with self._client.stream("POST", self._url, json=payload) as response:
                    if response.status_code != 200:
                        detail = (await response.aread()).decode("utf-8", errors="replace")[:1024]
                        if response.status_code == 400 and "enable-auto-tool-choice" in detail:
                            log.error(
                                "[v3ws] 推理服务未开启工具调用支持: 请在 serve 启动参数追加 "
                                "--enable-auto-tool-choice --tool-call-parser <parser>, "
                                "或设 V3WS_BACKEND__TOOLS_ENABLED=false 降级为普通对话"
                            )
                        raise BackendError(f"推理服务返回 {response.status_code}: {detail}", response.status_code)
                    async for line in response.aiter_lines():
                        for chunk in self._parse_sse_line(line, state):
                            if chunk.kind == KIND_AUDIO:
                                now = time.perf_counter()
                                if first_audio_at is None:
                                    first_audio_at = now
                                else:
                                    # 相邻音频块的到达间隔 = 模型产出上一块后、又花了多久才吐出这一块。
                                    # 该间隔远大于单块音频时长，说明模型产音频慢于实时（播放期会被补静音）。
                                    gap_ms = (now - last_audio_at) * 1000.0
                                    audio_gaps.append(gap_ms)
                                    chunk_ms = audio_util.bytes_to_ms(
                                        len(chunk.audio), chunk.sample_rate or self._model_cfg.output_sample_rate
                                    )
                                    log.debug(
                                        "[v3ws][diag] 上游音频块到达: reqId=%s, 第%d块, 距上块=%.0fms, "
                                        "本块音频=%.0fms, 即时产率=%.2fx实时",
                                        request.request_id, audio_seq + 1, gap_ms, chunk_ms,
                                        (chunk_ms / gap_ms) if gap_ms > 0 else 0.0,
                                    )
                                last_audio_at = now
                                audio_seq += 1
                                audio_bytes += len(chunk.audio)
                            yield chunk
            except httpx.HTTPError as exc:
                raise BackendError(f"推理服务通信失败: {exc}") from exc
        # 流正常结束：冲刷思考链剥离器缓冲区（处理末尾未闭合的标签前缀）
        flushed = state.think_stripper.flush()
        if flushed:
            state.text_len += len(flushed)
            yield TurnChunk(kind=KIND_TEXT, text=flushed)
        elapsed = time.perf_counter() - started
        audio_ms = audio_util.bytes_to_ms(audio_bytes, self._model_cfg.output_sample_rate)
        ttfp = f"{(first_audio_at - started) * 1000:.0f}ms" if first_audio_at else "无"
        log.info(
            "[v3ws] 轮次生成完成: reqId=%s, 耗时=%.0fms, 首音频=%s, 音频=%d字节(≈%.0fms), 文本=%d字, 工具调用=%d",
            request.request_id, elapsed * 1000, ttfp, audio_bytes, audio_ms, state.text_len, state.tool_calls,
        )
        # ── 诊断：本轮音频通道全景汇总（排查偶发音频异常必看，任何一项非 0/一致即存在可疑点）──
        #   audio_rates 集合 >1     → 采样率混拼，已触发部分块重采样，听感忽快忽慢
        #   audio_odd_chunks  >0     → 字节错位，听感为“乱码/外语”
        #   modality_missing_frames>0 → 上游 modality 字段不稳定，续帧可能被误归为文本
        #   modality_mismatch_frames>0→ 仅靠魔数兜底命中，协议一致性差
        #   b64_decode_failures >0   → Base64 帧不完整/含非法字符，音频静默丢帧
        #   multi_choice_frames   >0   → 单帧多 choice 但 modality 只能描述其一，存在相互误判风险
        #   text_looks_like_b64_frames>0 → 已确认音频误入文本，本轮 transcript/历史已被污染
        log.info(
            "[v3ws][diag] 轮次音频全景: reqId=%s, 音频块=%d, PCM字节=%d, 奇数块=%d, "
            "采样率集合=%s, modality缺失帧=%d, modality与魔数不一致帧=%d, "
            "Base64失败=%d, 多choice帧=%d, 疑似音频误入文本帧=%d",
            request.request_id, state.audio_chunks, state.audio_bytes, state.audio_odd_chunks,
            sorted(state.audio_rates) if state.audio_rates else "[]",
            state.modality_missing_frames, state.modality_mismatch_frames,
            state.b64_decode_failures, state.multi_choice_frames,
            state.text_looks_like_b64_frames,
        )
        # ── 上游产音频节奏汇总（佐证“模型慢于实时”导致播放断流；与 Java AudioPacer 补静音直接相关）──
        #   实时率 = 音频总时长 ÷ 生成耗时：<1 即模型产音频慢于播放速度，块间空窗必被 Java 补静音 → 听感卡顿。
        #   块间隔(平均/最大)：相邻音频块到达的墙上时间差；远大于「单块音频时长」即为模型侧断流铁证。
        #   注：本汇总仅在流**正常结束**时打印；被用户打断(cancel)的轮次生成器提前退出，不经过此处。
        if audio_seq > 0 and elapsed > 0:
            gen_ms = elapsed * 1000.0
            realtime_ratio = audio_ms / gen_ms if gen_ms > 0 else 0.0
            avg_gap = sum(audio_gaps) / len(audio_gaps) if audio_gaps else 0.0
            max_gap = max(audio_gaps) if audio_gaps else 0.0
            ttfa_ms = (first_audio_at - started) * 1000.0 if first_audio_at else 0.0
            log.info(
                "[v3ws][diag] 上游产音频节奏: reqId=%s, 音频块=%d, 音频总时长=%.0fms, 生成耗时=%.0fms, "
                "实时率(音频÷耗时)=%.2fx[%s], 首音频=%.0fms, 块间隔 平均=%.0fms/最大=%.0fms",
                request.request_id, audio_seq, audio_ms, gen_ms, realtime_ratio,
                "慢于实时·播放必断流补静音" if realtime_ratio < 1.0 else "快于实时", ttfa_ms, avg_gap, max_gap,
            )
            if realtime_ratio < 1.0:
                log.warning(
                    "[v3ws] ⚠ 上游音频生成慢于实时(实时率=%.2fx, 产1秒音频需%.1f秒): 单块音频≈%.0fms 却每≈%.0fms 才到一块, "
                    "Java AudioPacer 只能在块间空窗补静音 → 听感为卡顿/断句。根因在推理服务(GPU算力/模型变体/音频是否逐块流式合成), "
                    "非适配层; 建议: 换更快模型(如 flash)、确认 vLLM-Omni 逐块流式合成、降低单轮负载(prefill/max_tokens/tools)。reqId=%s",
                    realtime_ratio, (1.0 / realtime_ratio) if realtime_ratio > 0 else 0.0,
                    (audio_ms / audio_seq) if audio_seq else 0.0, avg_gap, request.request_id,
                )

    def _build_payload(self, request: TurnRequest, stream: bool) -> Dict[str, Any]:
        cfg = self._backend
        modalities: List[str] = ["text", "audio"] if request.wants_audio else ["text"]
        payload: Dict[str, Any] = {
            "model": request.model,
            "messages": request.messages,
            "modalities": modalities,
            "stream": stream,
            "temperature": request.temperature if request.temperature is not None else cfg.temperature,
            "top_p": request.top_p if request.top_p is not None else cfg.top_p,
            "max_tokens": request.max_tokens or cfg.max_tokens,
        }
        if stream:
            payload["stream_options"] = {"include_usage": True}
        if cfg.repetition_penalty and cfg.repetition_penalty != 1.0:
            payload["repetition_penalty"] = cfg.repetition_penalty
        if cfg.seed is not None:
            payload["seed"] = cfg.seed
        # 音频合成参数：音色/格式/语言。只要本轮需合成音频(wants_audio)就下发；
        # voice 为空则回退默认音色(model.voice，默认 Chelsie)，format 固定 wav、language 固定中文(zh)（两者均为硬编码固定值）
        if request.wants_audio:
            payload["audio"] = {
                "voice": request.voice or self._model_cfg.voice,
                "format": "wav",
                "language": _ADDITIONAL_INFO_LANGUAGE,
            }
        # vLLM-Omni CustomVoice 音色/语言透传（顶层 additional_information，与 OpenAI 风格 audio 参数相互独立）：
        #   language 固定中文、每轮始终下发；speaker 映射 Java 侧透传的音色（session.update 的 voice），
        #   未配置音色（voice 为空）时跳过 speaker 键，避免向推理服务下发无效参数。
        additional_information: Dict[str, Any] = {"language": _ADDITIONAL_INFO_LANGUAGE}
        if request.voice:
            additional_information |= {"speaker": request.voice, "task_type": "CustomVoice"}
        payload["additional_information"] = additional_information
        # ── 诊断日志：本轮下发的音色/语言三通道，排查「回复语音偶发外语/乱码」必看 ──
        #   audio.voice 与 additional_information.speaker/task_type 不同步时，上游可能时而走
        #   CustomVoice、时而回退 base 权重，导致语言/口音交替不稳定。
        if request.wants_audio:
            log.info(
                "[v3ws][diag] 本轮音色通道: reqId=%s, request.voice=%r, audio.voice=%s, "
                "additional.speaker=%s, additional.task_type=%s, additional.language=%s",
                request.request_id, request.voice,
                payload.get("audio", {}).get("voice", "-"),
                additional_information.get("speaker", "-"),
                additional_information.get("task_type", "-"),
                additional_information.get("language", "-"),
            )
        self._warn_voice_channel(request)
        if request.tools and cfg.tools_enabled:
            payload["tools"] = request.tools
            payload["tool_choice"] = "auto"
        if cfg.extra_body:
            # 显式透传的额外字段优先级最高（可覆盖上面任何键）
            payload.update(cfg.extra_body)
        # ── 诊断日志：上游请求 payload 概览（不打 messages 避免刷屏）──
        log.debug(
            "[v3ws][diag] 上游请求 payload: reqId=%s, keys=%s, modalities=%s, audio=%s, "
            "additional_information=%s, extra_body_keys=%s, tools=%d, messages=%d",
            request.request_id, sorted(payload.keys()), payload.get("modalities"),
            payload.get("audio"), payload.get("additional_information"),
            sorted(cfg.extra_body.keys()) if cfg.extra_body else [],
            len(payload.get("tools") or []), len(payload.get("messages") or []),
        )
        return payload

    def _warn_voice_channel(self, request: TurnRequest) -> None:
        """音色下发诊断日志（排查「回复语音语言/口音不稳定、偶发外语或乱码」）

        需要合成音频却没有音色（``request.voice`` 为空）时告警：``audio.voice`` 会回退默认音色
        (``model.voice``，默认 Chelsie)、``additional_information`` 也不带 ``speaker``，语言/口音可能
        不确定，正是「回复语音偶发外语/乱码」的高发条件，需检查 Java ``agent.voice`` 或 ``model.voice`` 配置。
        """
        if request.wants_audio and not request.voice:
            log.warning(
                "[v3ws] 本轮需合成音频但音色为空(speaker 未下发), audio.voice 回退默认音色(Chelsie), "
                "可能导致回复语音语言/口音不稳定; 请检查 Java agent.voice 或 model.voice 配置"
            )

    # ─────────────────────────── SSE 解析 ───────────────────────────

    def _parse_sse_line(self, line: str, state: _StreamState) -> List[TurnChunk]:
        if not line:
            return []
        text = line.strip()
        if not text.startswith("data:"):
            return []
        data = text[len("data:") :].strip()
        if not data or data == "[DONE]":
            return []
        try:
            obj = json.loads(data)
        except json.JSONDecodeError:
            log.debug("[v3ws] 忽略非法 SSE 数据帧: %.120s", data)
            return []
        return self._parse_chunk(obj, state)

    def _parse_chunk(self, obj: Dict[str, Any], state: _StreamState) -> List[TurnChunk]:
        """解析一个 SSE 对象；``choices`` 必须全量遍历（vLLM-Omni 把音频放在第二个 choice）"""
        out: List[TurnChunk] = []
        # 自部署 vLLM-Omni 用顶层 modality 区分载体："audio" 时 delta.content 是 Base64 WAV 而非文本
        chunk_modality = str(obj.get("modality") or "").strip().lower()
        choices = obj.get("choices") or []
        # ── 诊断：帧级 modality / choices 概况 ──
        #   顶层 modality 缺失 → 完全依赖魔数兜底，音频续帧（不带 RIFF 头）会被误入文本；
        #   choices > 1 → 单一 chunk_modality 无法描述不同载体的 choice，可能相互误判。
        if not chunk_modality:
            state.modality_missing_frames += 1
        if len(choices) > 1:
            state.multi_choice_frames += 1
            log.warning(
                "[v3ws][diag] SSE 帧包含 %d 个 choice 但顶层只有单一 modality=%r, "
                "可能导致不同载体的 choice 相互误判",
                len(choices), obj.get("modality"),
            )
        log.debug(
            "[v3ws][diag] SSE 帧: modality=%r, choices=%d, has_top_audio=%s, has_usage=%s",
            obj.get("modality"), len(choices),
            bool(obj.get("audio") or obj.get("output_audio")), bool(obj.get("usage")),
        )
        for choice in choices:
            if not isinstance(choice, dict):
                continue
            # 流式为 delta、非流式为 message
            delta = choice.get("delta") or choice.get("message") or {}
            if not isinstance(delta, dict):
                continue

            # 1) 文本 / 音频增量（同一 content 字段按 modality 分流）
            content = delta.get("content")
            if isinstance(content, str):
                modality_hit = chunk_modality == "audio"
                magic_hit = content.startswith(_B64_RIFF_PREFIX)
                if modality_hit or magic_hit:
                    # 诊断：仅魔数命中而 modality 漏发 → 上游协议不稳定，音频续帧存在被误入文本的风险
                    if magic_hit and not modality_hit:
                        state.modality_mismatch_frames += 1
                        log.warning(
                            "[v3ws][diag] content 以 UklGR 开头但顶层 modality=%r(非 'audio'), "
                            "已靠魔数兜底识别为音频; 上游 modality 字段不稳定",
                            obj.get("modality"),
                        )
                    # vLLM-Omni：整段 Base64 WAV 放在 delta.content，交给音频通道剥 RIFF 头并还原 PCM。
                    # declared_rate 传 None（源率未知）：由 _audio_chunks 优先取 RIFF 头里的真实源率，
                    # 续帧无头时继承本轮/后端已检测到的源率，而非一律按 output_sample_rate 兜底漏掉重采样。
                    out.extend(self._audio_chunks((content, "", None), state))
                else:
                    # 诊断：本轮已开音频后又出现的、看似 Base64 续帧的文本→ 极可能是音频帧因 modality
                    #   漏发且不带 RIFF 头而被误归为文本，会污染 transcript 与历史。
                    if state.audio_chunks > 0 and _looks_like_b64(content):
                        state.text_looks_like_b64_frames += 1
                        log.warning(
                            "[v3ws][diag] 疑似音频续帧被误归为文本: len=%d, 前 32 字=%r, modality=%r; "
                            "已推入 transcript 并可能污染历史",
                            len(content), content[:32], obj.get("modality"),
                        )
                    self._push_text(out, content, "content", state)
            elif isinstance(content, list):
                # 多模态分片形态：[{"type":"text","text":"..."}]
                for part in content:
                    if isinstance(part, dict) and isinstance(part.get("text"), str):
                        self._push_text(out, part["text"], "content", state)

            # 2) 音频增量（逐 choice 解析）：兼容 delta.audio / delta.output_audio 标准形态
            extracted = self._pick_audio([delta.get("audio"), delta.get("output_audio")], None)
            if extracted is not None:
                out.extend(self._audio_chunks(extracted, state))

            # 3) 工具调用增量
            for tool_call in delta.get("tool_calls") or []:
                if not isinstance(tool_call, dict):
                    continue
                function = tool_call.get("function") or {}
                index = tool_call.get("index")
                call_id = str(tool_call.get("id") or "")
                if call_id:
                    state.tool_calls += 1
                out.append(
                    TurnChunk(
                        kind=KIND_TOOL_ARGS,
                        tool_index=int(index) if isinstance(index, int) else 0,
                        call_id=call_id,
                        name=str(function.get("name") or ""),
                        arguments_delta=str(function.get("arguments") or ""),
                    )
                )

            # 4) 结束原因：多个 choice 各自带终因，只认首个，避免后到的覆盖前一个
            reason = choice.get("finish_reason")
            if reason and not state.finish_reason:
                state.finish_reason = str(reason)
                out.append(TurnChunk(kind=KIND_FINISH, finish_reason=state.finish_reason))

        # 5) 顶层 audio 兜底：部分框架不走 choices；已拿到音频时不重复计入
        if not any(c.kind == KIND_AUDIO for c in out):
            extracted = self._pick_audio([obj.get("audio"), obj.get("output_audio")], obj)
            if extracted is not None:
                out.extend(self._audio_chunks(extracted, state))
        if obj.get("usage"):
            out.append(TurnChunk(kind=KIND_USAGE, usage=dict(obj["usage"])))
        return out

    @staticmethod
    def _content_is_audio(content: str, modality: str) -> bool:
        """判断 ``delta.content`` 是否为音频载体（而非文本）

        两条识别路径，任一命中即按音频处理：

        1. 顶层 ``modality=="audio"``：自部署 vLLM-Omni 的显式协议标记；
        2. ``content`` 以 ``UklGR``（Base64 "RIFF"）开头：WAV 容器魔数兜底，
           防止个别版本漏发 modality 字段时音频再次误入文本。
        """
        if modality == "audio":
            return True
        return content.startswith(_B64_RIFF_PREFIX)

    @staticmethod
    def _push_text(out: List[TurnChunk], text: str, source: str, state: _StreamState) -> None:
        """文本增量去重 + 思考链剥离

        ``content`` 与 ``audio.transcript`` 是同一段文本的两种载体，只认先到的那种。
        所有文本增量经 ``_ThinkStripper`` 过滤后再下发，确保 Java 侧永远看不到
        ``<think>...</think>`` 块（即使模型侧 enable_thinking 未关闭）。
        """
        if not text:
            return
        # 防御：Base64 WAV 误入文本载体（协议异常/漏发 modality）一律丢弃，
        # 否则整段音频会被当文本下发（无声）并污染历史，导致下一轮 prompt token 撑爆上限
        if text.startswith(_B64_RIFF_PREFIX):
            log.warning("[v3ws] 丢弃疑似 Base64 WAV 的文本载体(%d字, source=%s), 已避免音频误入文本与历史污染",
                        len(text), source)
            return
        if state.text_source and state.text_source != source:
            return
        state.text_source = source
        stripped = state.think_stripper.feed(text)
        if stripped:
            state.text_len += len(stripped)
            out.append(TurnChunk(kind=KIND_TEXT, text=stripped))

    def _audio_chunks(self, extracted, state: _StreamState) -> List[TurnChunk]:  # noqa: ANN001
        raw_b64, transcript, declared_rate = extracted
        out: List[TurnChunk] = []
        payload = audio_util.b64_decode(raw_b64)
        if not payload and raw_b64:
            # Base64 解码失败（非法字符/缺失 padding）→ 本帧音频静默丢弃，下游仅听到断音
            state.b64_decode_failures += 1
            log.warning(
                "[v3ws][diag] Base64 解码失败, 本帧音频已丢弃: b64_len=%d, b64_len%%4=%d, 前 32 字=%r",
                len(raw_b64), len(raw_b64) % 4, raw_b64[:32],
            )
        if payload:
            # 后端回的可能不是裸 PCM 而是完整 WAV（RIFF 容器），
            # 必须剥掉 RIFF 头并以其 fmt 块里的真实采样率为准
            pcm, wav_rate = audio_util.wav_unwrap(payload)
            if pcm:
                # 源采样率判定优先级（决定 response_runner 是否重采样到 output_sample_rate）：
                #   1) wav_rate          —— 本块 RIFF 头里的真实源率（最权威，仅首帧/整段 WAV 有）
                #   2) declared_rate     —— 响应显式携带的 sample_rate_hz（标准 OpenAI 音频对象）
                #   3) state.source_rate —— 本轮此前已检测到的源率（流式**续帧无头**时继承，核心修复）
                #   4) backend_audio_sample_rate —— 配置显式指定的源率（上游只回裸 PCM、从无 WAV 头时）
                #   5) output_sample_rate —— 最终兜底 24000
                # 关键：vLLM-Omni 流式仅首帧带头，续帧若一律按 5) 兜底就会漏掉重采样，
                #       当真实源率≠24000（如 48000）时续帧被当成 24kHz 播放 → 半速、低八度（“低沉缓慢”）。
                if wav_rate and wav_rate != self._detected_source_rate:
                    if self._detected_source_rate:
                        log.info("[v3ws] 上游音频源采样率更新: %dHz → %dHz", self._detected_source_rate, wav_rate)
                    else:
                        # 后端被全部会话共享、无法感知每会话协商出的下行目标率（电话话路=8000，Omni V3=24000），
                        # 故此处只报告**检测到的上游源率**并刷新后端级缓存；是否重采样由响应执行器按会话协商
                        # 目标率判定并另行日志（避免与 response_runner 的“已启用重采样”自相矛盾）。
                        log.info("[v3ws] 检测到上游音频源采样率=%dHz (后端级源率缓存已刷新; 下行目标率按会话协商, 重采样由响应执行器判定)",
                                 wav_rate)
                    self._detected_source_rate = wav_rate
                if wav_rate:
                    state.source_rate = wav_rate
                effective_rate = (
                    wav_rate
                    or declared_rate
                    or state.source_rate
                    or self._model_cfg.backend_audio_sample_rate
                    or self._model_cfg.output_sample_rate
                )
                state.audio_chunks += 1
                state.audio_bytes += len(pcm)
                state.audio_rates.add(effective_rate)
                # 诊断：奇数字节 PCM 与下一块拼接时会造成 16bit 采样点错位（高低字节互换）→
                #   听感完全变为另一种语言/乱码，是“偶发外语感”的典型字节级根因。
                if len(pcm) % 2:
                    state.audio_odd_chunks += 1
                    log.warning(
                        "[v3ws][diag] 音频块长度为奇数(%d 字节), 与下一块拼接将造成 16bit 采样点错位; "
                        "上游应按采样点对齐切块",
                        len(pcm),
                    )
                log.debug(
                    "[v3ws][diag] 音频块: b64_len=%d, payload_len=%d, pcm_len=%d, "
                    "wav_rate=%s, declared_rate=%s, effective_rate=%d, aligned=%s",
                    len(raw_b64), len(payload), len(pcm), wav_rate, declared_rate,
                    effective_rate, len(pcm) % 2 == 0,
                )
                out.append(TurnChunk(kind=KIND_AUDIO, audio=pcm, sample_rate=effective_rate))
        self._push_text(out, transcript, "transcript", state)
        return out

    def _pick_audio(self, candidates: List[Any], obj: Optional[Dict[str, Any]]):
        """从多种响应形态中抽取音频：返回 ``(base64, transcript, sample_rate|None)`` 或 None

        ``sample_rate`` 仅在响应**显式**携带 ``sample_rate_hz`` 时返回真实值，否则返回 None，
        交由 ``_audio_chunks`` 按「RIFF 头 → 本轮已检测源率 → 配置兜底 → output_sample_rate」
        的优先级判定，避免在此处武断填 output_sample_rate 而掩盖真实源率、漏掉重采样。
        """
        for candidate in candidates:
            if isinstance(candidate, str) and candidate:
                return candidate, "", None
            if isinstance(candidate, dict):
                raw = candidate.get("data") or candidate.get("audio") or candidate.get("base64")
                if isinstance(raw, str) and raw:
                    sample_rate = (
                        candidate.get("sample_rate_hz")
                        or candidate.get("sample_rate")
                        or (obj.get("sample_rate_hz") if obj else None)
                    )
                    return raw, str(candidate.get("transcript") or ""), (int(sample_rate) if sample_rate else None)
        return None

    # ─────────────────────────── 复用模型做 ASR ───────────────────────────

    async def transcribe(self, pcm: bytes, sample_rate: int, language: str = "zh") -> str:
        """``asr.provider=omni``：让 Omni 模型只做转写（额外一次纯文本生成，复用端对端 ASR 能力）

        必须走**流式**：阿里云百炼(DashScope)兼容模式的 Omni 模型只支持 ``stream=True``，非流式会被 400
        拒绝；流式对自部署 vLLM-Omni 同样适用，故统一复用 ``stream_turn`` 只取文本增量拼成转写。
        ``wants_audio=False`` 令 ``modalities=["text"]``、不下发 audio 参数。
        """
        if not pcm:
            return ""
        content = [
            self._audio_part(pcm, sample_rate),
            {"type": "text", "text": "请把这段用户语音逐字转写为文本，只输出转写结果，不要翻译、不要解释。"},
        ]
        request = TurnRequest(
            request_id="asr",
            model=self._model_cfg.default_model,
            messages=[{"role": "user", "content": content}],
            wants_audio=False,
            max_tokens=512,
        )
        parts: List[str] = []
        async for chunk in self.stream_turn(request):
            if chunk.kind == KIND_TEXT and chunk.text:
                parts.append(chunk.text)
        return "".join(parts).strip()

    # ─────────────────────────── 音频入参构造 ───────────────────────────

    def audio_content_part(self, pcm: bytes, sample_rate: int) -> Dict[str, Any]:
        """按配置风格构造用户音频消息片段（会话层组装 messages 时调用）"""
        return self._audio_part(pcm, sample_rate)

    def _audio_part(self, pcm: bytes, sample_rate: int) -> Dict[str, Any]:
        # 与主轮次共用 base.audio_content_part，避免两处音频入参逻辑各自漂移：
        # audio_url(vLLM) / input_audio(OpenAI 原生) / dashscope(百炼，data 带 "data:;base64," 前缀)
        return audio_content_part(self._backend.audio_input_style, pcm, sample_rate)

    # ─────────────────────────── 生命周期 ───────────────────────────

    async def health(self) -> bool:
        try:
            resp = await self._client.get("/models", timeout=5.0)
            return resp.status_code in (200, 401, 404)
        except httpx.HTTPError as exc:
            log.warning("[v3ws] 推理服务探活失败: %s", exc)
            return False

    async def close(self) -> None:
        await self._client.aclose()
