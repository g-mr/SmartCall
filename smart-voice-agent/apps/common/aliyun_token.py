"""阿里云 NLS Token 管理：CreateToken（POP 协议 HMAC-SHA1 签名）+ 缓存自动续期。

要点：
  * Token 全局缓存复用（ASR/TTS 共用），距过期 10 分钟内自动刷新；
  * 首次获取放在 worker 启动/进房初期完成，避免电话接通时才去换 Token；
  * 刷新加锁，避免并发重复请求。
"""

from __future__ import annotations

import asyncio
import base64
import hashlib
import hmac
import ssl
import time
import uuid
from datetime import datetime, timezone
from typing import Protocol
from urllib.parse import quote

import aiohttp
import certifi

from ..logging_utils import StageTimer, logger

# 距过期还有这么多秒时就提前刷新
_REFRESH_AHEAD = 600.0


class NlsTokenProvider(Protocol):
    """NLS 插件依赖的 Token 提供者契约：``AliyunTokenManager`` 与
    ``StaticTokenManager`` 均结构化满足，插件只按此注入、不感知具体实现。"""

    async def get_token(self) -> str: ...


def _percent_encode(value: str) -> str:
    """POP 协议规定的 URL 编码：空格→%20、*→%2A、%7E→~。"""
    return quote(str(value), safe="~")


def _sign_request(params: dict[str, str], ak_secret: str) -> str:
    """按 POP 协议对请求参数做 HMAC-SHA1 签名，返回签名值（未编码）。"""
    # 1. 参数按字典序排序并做规范化编码
    canonical = "&".join(
        f"{_percent_encode(k)}={_percent_encode(v)}" for k, v in sorted(params.items())
    )
    # 2. 构造待签名字符串：GET&%2F&<编码后的规范化串>
    string_to_sign = "GET&%2F&" + _percent_encode(canonical)
    # 3. HMAC-SHA1 + Base64，密钥须追加一个 "&"
    digest = hmac.new(
        (ak_secret + "&").encode(), string_to_sign.encode(), hashlib.sha1
    ).digest()
    return base64.b64encode(digest).decode()


class AliyunTokenManager:
    """NLS 临时 Token 的获取与缓存。线程不安全，仅限单事件循环内使用。"""

    def __init__(
        self,
        *,
        ak_id: str,
        ak_secret: str,
        endpoint: str = "https://nls-meta.cn-shanghai.aliyuncs.com/",
        region: str = "cn-shanghai",
    ) -> None:
        self._ak_id = ak_id
        self._ak_secret = ak_secret
        self._endpoint = endpoint
        self._region = region
        self._token: str = ""
        self._expire_at: float = 0.0
        self._lock = asyncio.Lock()
        self._http: aiohttp.ClientSession | None = None
        self._loop: asyncio.AbstractEventLoop | None = None

    def _bind_loop(self) -> None:
        """跟随当前事件循环：Windows 下 LiveKit 每通电话跑在新线程/新事件循环，
        单例里绑定在旧循环上的 session/lock 必须丢弃重建，否则 aiohttp 会抛
        "Timeout context manager should be used inside a task"。"""
        loop = asyncio.get_running_loop()
        if self._loop is not loop:
            # 旧循环已关闭，session 无法正常 await close，只能直接丢弃
            self._http = None
            self._lock = asyncio.Lock()
            self._loop = loop

    async def get_token(self) -> str:
        """返回可用 Token；缓存有效直接复用，快过期或没有则刷新。"""
        if self._token and time.time() < self._expire_at - _REFRESH_AHEAD:
            return self._token
        self._bind_loop()
        async with self._lock:
            # 双检：等锁期间可能已被其他协程刷新
            if self._token and time.time() < self._expire_at - _REFRESH_AHEAD:
                return self._token
            await self._refresh()
            return self._token

    async def _refresh(self) -> None:
        timer = StageTimer("获取阿里云NLS Token")
        params = {
            "AccessKeyId": self._ak_id,
            "Action": "CreateToken",
            "Version": "2019-02-28",
            "Format": "JSON",
            "RegionId": self._region,
            "Timestamp": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
            "SignatureMethod": "HMAC-SHA1",
            "SignatureVersion": "1.0",
            "SignatureNonce": str(uuid.uuid4()),
        }
        signature = _sign_request(params, self._ak_secret)
        query = "Signature=" + _percent_encode(signature) + "&" + "&".join(
            f"{_percent_encode(k)}={_percent_encode(v)}" for k, v in sorted(params.items())
        )
        url = self._endpoint.rstrip("/") + "/?" + query

        http = self._ensure_http()
        async with http.get(url) as resp:
            body = await resp.json(content_type=None)
            if resp.status != 200 or "Token" not in body:
                # 失败时错误字段可能是 Code/Message（POP 网关）或 ErrCode/ErrMsg（NLS 业务层）
                code = body.get("Code") or body.get("ErrCode")
                msg = body.get("Message") or body.get("ErrMsg")
                raise RuntimeError(
                    f"获取NLS Token失败：HTTP {resp.status}，错误码={code}，信息={msg}"
                )
            self._token = body["Token"]["Id"]
            self._expire_at = float(body["Token"]["ExpireTime"])
        remain_h = (self._expire_at - time.time()) / 3600.0
        timer.done(f"有效期还剩 {remain_h:.1f} 小时")

    def _ensure_http(self) -> aiohttp.ClientSession:
        if self._http is None or self._http.closed:
            ssl_ctx = ssl.create_default_context(cafile=certifi.where())
            self._http = aiohttp.ClientSession(
                connector=aiohttp.TCPConnector(ssl=ssl_ctx),
                timeout=aiohttp.ClientTimeout(total=10),
            )
        return self._http

    async def aclose(self) -> None:
        if self._http is not None and not self._http.closed:
            await self._http.close()
        self._http = None


class StaticTokenManager:
    """Java 预取的 NLS Token（``AliyunTokenAuth``）：只回呈、不自签、不刷新。

    与 :class:`AliyunTokenManager` 同构（``async get_token()``），供 NLS 插件按
    统一契约注入。Token 由 Java 用部署级凭证换取并随会话快照下发；过期即报错，
    由 Java 在 resync 时重新下发，Python 不持有 AK、不自行续签（§6.3 L401）。
    """

    def __init__(self, *, token: str, expires_at: int) -> None:
        self._token = token
        self._expires_at = float(expires_at)

    async def get_token(self) -> str:
        if time.time() >= self._expires_at:
            raise RuntimeError("NLS Token 已过期，需 Java 重新下发会话快照")
        return self._token

    async def aclose(self) -> None:  # 与 AliyunTokenManager 同构，无持有资源
        return None
