"""LiveKit SIP 运行期对象的声明式注册与对账。

customize 路径下，来电要能落进 Java 创建的房间，LiveKit 服务器里必须存在三类对象：
  1. inbound trunk —— 只放行受控 Asterisk 来源并带认证（§4.5 L311）；
  2. callee dispatch rule —— ``room_prefix=""``、``randomize=false``，把 To 用户部分
     （==Java CreateDispatch 建的 roomName）路由到对应房间（§4.5 L312）；
  3. outbound trunk —— （可选）AI 外呼回 PSTN 的出局网关。

这些对象持久化在 LiveKit 的 Redis 里，但可能被清空/迁移/误删，或参数与 .env 漂移。
本模块以 **.env（``config.SIP_*``）为唯一权威声明**做对账：

  * 对象缺失 → ``create``；
  * 存在但受管字段漂移 → ``update`` 整体覆盖（用 update 而非 delete+create，避免
    中间态窗口里来电无 trunk/dispatch 可用）；
  * 一致 → 不动。

按名称匹配既有对象，只管理本模块声明的对象，一律不删除其他线路/规则（§4.5 L315）。

落点在 worker 而非独立管理服务：smart-voice-agent 手里的 ``LIVEKIT_API_KEY/SECRET`` 经 SDK
自签令牌默认即带 ``sip:admin=true``（``livekit/api/sip_service.py``），注册 trunk 零新增
凭证、零扩权；worker 常驻，启动对账 + 周期自检能在对象被误删后自动重建，保证来电可落房间。

任何失败都只记日志、一律不上抛：SIP 暂不可达不应阻断 worker 启动（dashscope 路径不
依赖 SIP），周期自检会重试。
"""

from __future__ import annotations

import asyncio
import threading
import time

from livekit import api

from . import config
from .logging_utils import logger, redact_secrets

# SIP 传输协议名 → proto 枚举（outbound trunk 用）
_TRANSPORTS = {
    "auto": api.SIPTransport.SIP_TRANSPORT_AUTO,
    "udp": api.SIPTransport.SIP_TRANSPORT_UDP,
    "tcp": api.SIPTransport.SIP_TRANSPORT_TCP,
    "tls": api.SIPTransport.SIP_TRANSPORT_TLS,
}

# 周期自检间隔下限（秒）：防误配成极小值把 LiveKit Twirp 打爆
_MIN_INTERVAL_S = 30.0


def _http_url() -> str:
    """REST/Twirp 走 http(s)，把 worker 用的 ws(s) 前缀换掉。"""
    return config.LIVEKIT_URL.replace("wss://", "https://").replace("ws://", "http://")


def _client() -> api.LiveKitAPI:
    """新建 LiveKit API 客户端（调用方负责 aclose）。"""
    return api.LiveKitAPI(
        url=_http_url(),
        api_key=config.LIVEKIT_API_KEY,
        api_secret=config.LIVEKIT_API_SECRET,
    )


def _transport_enum(name: str) -> int:
    value = _TRANSPORTS.get((name or "udp").strip().lower())
    if value is None:
        raise ValueError(f"不支持的 SIP 传输协议：{name}（可选 {', '.join(_TRANSPORTS)}）")
    return value


def _allowed_addresses() -> list[str]:
    """inbound 放行来源：显式配置优先，否则回退 ``SIP_TRUNK_ADDRESS`` 的主机段。"""
    if config.SIP_INBOUND_ALLOWED_ADDRESSES:
        return list(config.SIP_INBOUND_ALLOWED_ADDRESSES)
    host = config.SIP_TRUNK_ADDRESS.split(":")[0].strip()
    return [host] if host else []


# --------------------------------------------------------------------------- #
# 目标状态（desired）：完全由 config.SIP_* 声明，是对账的唯一权威
# --------------------------------------------------------------------------- #
def _desired_inbound() -> api.SIPInboundTrunkInfo:
    return api.SIPInboundTrunkInfo(
        name=config.SIP_INBOUND_NAME,
        numbers=list(config.SIP_INBOUND_NUMBERS),
        allowed_addresses=_allowed_addresses(),
        allowed_numbers=list(config.SIP_INBOUND_ALLOWED_NUMBERS),
        auth_username=config.SIP_AUTH_USERNAME,
        auth_password=config.SIP_AUTH_PASSWORD,
        krisp_enabled=False,
    )


def _desired_outbound() -> api.SIPOutboundTrunkInfo:
    return api.SIPOutboundTrunkInfo(
        name=config.SIP_OUTBOUND_NAME,
        address=config.SIP_OUTBOUND_ADDRESS,
        numbers=list(config.SIP_OUTBOUND_NUMBERS),
        auth_username=config.SIP_AUTH_USERNAME,
        auth_password=config.SIP_AUTH_PASSWORD,
        transport=_transport_enum(config.SIP_OUTBOUND_TRANSPORT),
    )


def _desired_dispatch(inbound_trunk_id: str) -> api.SIPDispatchRuleInfo:
    return api.SIPDispatchRuleInfo(
        name=config.SIP_DISPATCH_NAME,
        trunk_ids=[inbound_trunk_id] if inbound_trunk_id else [],
        rule=api.SIPDispatchRule(
            dispatch_rule_callee=api.SIPDispatchRuleCallee(
                room_prefix=config.SIP_DISPATCH_ROOM_PREFIX,
                randomize=config.SIP_DISPATCH_RANDOMIZE,
            )
        ),
    )


# --------------------------------------------------------------------------- #
# 漂移检测：只比对 .env 声明的受管字段，返回漂移字段名（供日志，不含密码值）
# --------------------------------------------------------------------------- #
def _inbound_drift(cur: api.SIPInboundTrunkInfo, want: api.SIPInboundTrunkInfo) -> list[str]:
    diff: list[str] = []
    if list(cur.numbers) != list(want.numbers):
        diff.append("numbers")
    if list(cur.allowed_addresses) != list(want.allowed_addresses):
        diff.append("allowed_addresses")
    if list(cur.allowed_numbers) != list(want.allowed_numbers):
        diff.append("allowed_numbers")
    if (cur.auth_username or "") != (want.auth_username or ""):
        diff.append("auth_username")
    # 密码仅在 LiveKit 回显了现值时才可校验；回显为空（被屏蔽）时不据此判漂移，
    # 避免每周期误判为漂移而反复 update。create 或另有漂移时仍会带上密码。
    if cur.auth_password and cur.auth_password != want.auth_password:
        diff.append("auth_password")
    return diff


def _outbound_drift(cur: api.SIPOutboundTrunkInfo, want: api.SIPOutboundTrunkInfo) -> list[str]:
    diff: list[str] = []
    if (cur.address or "") != (want.address or ""):
        diff.append("address")
    if list(cur.numbers) != list(want.numbers):
        diff.append("numbers")
    if (cur.auth_username or "") != (want.auth_username or ""):
        diff.append("auth_username")
    if cur.transport != want.transport:
        diff.append("transport")
    if cur.auth_password and cur.auth_password != want.auth_password:
        diff.append("auth_password")
    return diff


def _dispatch_drift(cur: api.SIPDispatchRuleInfo, want: api.SIPDispatchRuleInfo) -> list[str]:
    diff: list[str] = []
    if list(cur.trunk_ids) != list(want.trunk_ids):
        diff.append("trunk_ids")
    # 规则类型必须是 callee；被改成 individual/direct 也视为漂移（整体覆盖纠回）
    if not cur.rule.HasField("dispatch_rule_callee"):
        diff.append("rule_type")
    else:
        cc, wc = cur.rule.dispatch_rule_callee, want.rule.dispatch_rule_callee
        if (cc.room_prefix or "") != (wc.room_prefix or ""):
            diff.append("room_prefix")
        if bool(cc.randomize) != bool(wc.randomize):
            diff.append("randomize")
    return diff


# --------------------------------------------------------------------------- #
# 逐对象对账：缺失即建、漂移即 update 覆盖、一致不动；同名多条只对账第一条
# --------------------------------------------------------------------------- #
async def _reconcile_inbound(lkapi: api.LiveKitAPI) -> str:
    """对账 inbound trunk，返回其 trunk_id（供 callee dispatch 绑定）。"""
    want = _desired_inbound()
    res = await lkapi.sip.list_inbound_trunk(api.ListSIPInboundTrunkRequest())
    match = [t for t in res.items if t.name == want.name]
    if not match:
        created = await lkapi.sip.create_inbound_trunk(
            api.CreateSIPInboundTrunkRequest(trunk=want)
        )
        logger.info("【SIP】inbound trunk 已创建：%s -> %s", want.name, created.sip_trunk_id)
        return created.sip_trunk_id
    cur = match[0]
    if len(match) > 1:
        logger.warning(
            "【SIP】inbound trunk 同名 %d 条，只对账第一条 %s，其余不动（不删其他线路）",
            len(match), cur.sip_trunk_id,
        )
    diff = _inbound_drift(cur, want)
    if diff:
        await lkapi.sip.update_inbound_trunk(cur.sip_trunk_id, want)
        logger.info("【SIP】inbound trunk 漂移已覆盖：%s 字段=%s", want.name, diff)
    else:
        logger.debug("【SIP】inbound trunk 一致：%s", want.name)
    return cur.sip_trunk_id


async def _reconcile_outbound(lkapi: api.LiveKitAPI) -> None:
    """对账 outbound trunk；未配置出局网关地址则跳过。"""
    if not config.SIP_OUTBOUND_ADDRESS:
        logger.debug("【SIP】未配置 SIP_OUTBOUND_ADDRESS，跳过 outbound trunk")
        return
    want = _desired_outbound()
    res = await lkapi.sip.list_outbound_trunk(api.ListSIPOutboundTrunkRequest())
    match = [t for t in res.items if t.name == want.name]
    if not match:
        created = await lkapi.sip.create_outbound_trunk(
            api.CreateSIPOutboundTrunkRequest(trunk=want)
        )
        logger.info(
            "【SIP】outbound trunk 已创建：%s -> %s（网关 %s）",
            want.name, created.sip_trunk_id, want.address,
        )
        return
    cur = match[0]
    if len(match) > 1:
        logger.warning(
            "【SIP】outbound trunk 同名 %d 条，只对账第一条 %s，其余不动（不删其他线路）",
            len(match), cur.sip_trunk_id,
        )
    diff = _outbound_drift(cur, want)
    if diff:
        await lkapi.sip.update_outbound_trunk(cur.sip_trunk_id, want)
        logger.info("【SIP】outbound trunk 漂移已覆盖：%s 字段=%s", want.name, diff)
    else:
        logger.debug("【SIP】outbound trunk 一致：%s", want.name)


async def _reconcile_dispatch(lkapi: api.LiveKitAPI, inbound_trunk_id: str) -> None:
    """对账 callee dispatch rule；须绑定 inbound trunk，故后者缺失时跳过。"""
    if not inbound_trunk_id:
        logger.warning("【SIP】无 inbound trunk id，跳过 callee dispatch（dispatch 须绑定 inbound）")
        return
    want = _desired_dispatch(inbound_trunk_id)
    res = await lkapi.sip.list_dispatch_rule(api.ListSIPDispatchRuleRequest())
    match = [r for r in res.items if r.name == want.name]
    if not match:
        created = await lkapi.sip.create_dispatch_rule(
            api.CreateSIPDispatchRuleRequest(dispatch_rule=want)
        )
        logger.info(
            "【SIP】callee dispatch 已创建：%s -> %s（绑定 inbound %s）",
            want.name, created.sip_dispatch_rule_id, inbound_trunk_id,
        )
        return
    cur = match[0]
    if len(match) > 1:
        logger.warning(
            "【SIP】callee dispatch 同名 %d 条，只对账第一条 %s，其余不动（不删其他规则）",
            len(match), cur.sip_dispatch_rule_id,
        )
    diff = _dispatch_drift(cur, want)
    if diff:
        await lkapi.sip.update_dispatch_rule(cur.sip_dispatch_rule_id, want)
        logger.info("【SIP】callee dispatch 漂移已覆盖：%s 字段=%s", want.name, diff)
    else:
        logger.debug("【SIP】callee dispatch 一致：%s", want.name)


async def reconcile(lkapi: api.LiveKitAPI) -> None:
    """一次完整对账：inbound → outbound → callee dispatch（dispatch 依赖 inbound id）。"""
    inbound_id = await _reconcile_inbound(lkapi)
    await _reconcile_outbound(lkapi)
    await _reconcile_dispatch(lkapi, inbound_id)


async def ensure_sip_objects() -> None:
    """对账入口：建客户端 → 对账 → 关闭。任何异常只记日志、一律不上抛（不阻断 worker）。"""
    if not config.SIP_PROVISION_ENABLED:
        logger.info("【SIP】SIP_PROVISION_ENABLED=false，跳过 SIP 对象注册")
        return
    if not config.SIP_TRUNK_ADDRESS and not config.SIP_INBOUND_ALLOWED_ADDRESSES:
        # 放行来源全空时若强建 inbound，等于开放任意外部号码加入业务房间（§4.5 L311 禁止），
        # 故整体跳过并告警，而不是建一个不安全的 trunk。
        logger.warning(
            "【SIP】未配置 SIP_TRUNK_ADDRESS / SIP_INBOUND_ALLOWED_ADDRESSES，跳过注册"
            "（customize 来电将无法落房间；dashscope 路径不受影响）"
        )
        return
    lkapi = _client()
    try:
        await reconcile(lkapi)
    except Exception as exc:  # noqa: BLE001 上游异常繁杂（Twirp/网络），统一记日志不阻断
        logger.error(
            "【SIP】对象注册失败（不影响 worker 启动，周期自检将重试）：%s",
            redact_secrets(exc),
        )
    finally:
        await lkapi.aclose()


def _self_check_loop(interval: float) -> None:
    """后台自检线程体：每 interval 秒对账一次，单次失败不退出线程。"""
    while True:
        time.sleep(interval)
        try:
            asyncio.run(ensure_sip_objects())
        except Exception:  # noqa: BLE001 自检线程一律不因单次失败退出
            logger.exception("【SIP】周期自检异常（继续下一轮）")


def start_self_check() -> None:
    """启动后台周期自检线程（daemon）。

    ``cli.run_app()`` 独占主事件循环，故自检放独立线程、每轮用 ``asyncio.run`` 起临时环，
    与 worker 主循环解耦；``daemon=True`` 保证不阻塞进程退出。对象被误删/漂移后据此自动纠偏。
    """
    if not config.SIP_PROVISION_ENABLED:
        return
    interval = max(_MIN_INTERVAL_S, config.SIP_PROVISION_INTERVAL)
    threading.Thread(
        target=_self_check_loop, args=(interval,), name="sip-self-check", daemon=True
    ).start()
    logger.info("【SIP】周期自检已启动：每 %.0fs 对账一次", interval)
