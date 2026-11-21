"""HTTP SSE transport for LLM providers that use the LiveKit stream contract."""

import json
import ssl
import time
from collections.abc import AsyncIterable, AsyncIterator
from contextlib import aclosing
from typing import Any

import aiohttp
import certifi
from livekit.agents import APIConnectionError, APIStatusError, APITimeoutError, llm
from livekit.agents.types import APIConnectOptions

from ..logging_utils import logger

_SSL_CONTEXT = ssl.create_default_context(cafile=certifi.where())


async def _events(lines: AsyncIterable[bytes]) -> AsyncIterator[dict[str, Any]]:
    data = []
    async for line in lines:
        line = line.rstrip(b"\r\n")
        if line.startswith(b"data:"):
            data.append(line[5:].lstrip(b" "))
        elif not line and data:
            payload = b"\n".join(data)
            data.clear()
            if payload == b"[DONE]":
                return
            event = json.loads(payload)
            if not isinstance(event, dict):
                raise ValueError("expected a JSON object")
            yield event


class SSELLM(llm.LLM):
    def __init__(self, *, model: str, endpoint: str, api_key: str,
                 headers: dict[str, str] | None = None) -> None:
        super().__init__()
        self._model = model
        self._endpoint = endpoint
        self._client = aiohttp.ClientSession(
            # A telephone turn can span more than aiohttp's default 15-second idle
            # window. Keep its HTTP/TLS connection warm across speech and pauses.
            connector=aiohttp.TCPConnector(
                ssl=_SSL_CONTEXT, keepalive_timeout=120.0, ttl_dns_cache=300,
            ),
            headers={"Authorization": f"Bearer {api_key}", "Accept": "text/event-stream", **(headers or {})},
        )

    @property
    def model(self) -> str:
        return self._model

    def _check_response_status(self, response: aiohttp.ClientResponse) -> None:
        status = response.status
        if status == 200:
            return
        message = f"{self.provider} LLM request failed"
        if status == 401:
            message = f"{self.provider} LLM authentication failed. Check the API key configured for this model"
        raise APIStatusError(
            message, status_code=status, request_id=response.headers.get("x-request-id"),
            retryable=status in (408, 429) or status >= 500,
        )

    async def prewarm_connection(self) -> None:
        """Establish HTTP/TLS before callers speak, without running a completion."""
        started_at = time.perf_counter()
        try:
            async with self._client.head(
                self._endpoint, allow_redirects=False, timeout=aiohttp.ClientTimeout(total=5),
            ) as response:
                # Generation routes commonly reject HEAD with 400/405. The HTTP
                # connection is warm nevertheless; generation still validates its
                # own status. Authentication failures must not be hidden here.
                if response.status in (401, 403):
                    self._check_response_status(response)
                if 300 <= response.status < 400:
                    raise APIConnectionError(f"{self.provider} LLM warmup redirected")
                logger.info("【LLM】HTTP 连接预热完成 %.0fms HEAD状态=%d（未调用模型生成）",
                            (time.perf_counter() - started_at) * 1000, response.status)
        except TimeoutError:
            raise APITimeoutError() from None
        except aiohttp.ClientError:
            raise APIConnectionError(f"{self.provider} LLM warmup connection failed") from None

    async def aclose(self) -> None:
        await super().aclose()
        await self._client.close()


class SSEStream(llm.LLMStream):
    def __init__(self, model: SSELLM, *, chat_ctx: llm.ChatContext, tools: list[llm.Tool],
                 conn_options: APIConnectOptions, payload: dict[str, Any]) -> None:
        self._model = model
        self._payload = payload
        super().__init__(model, chat_ctx=chat_ctx, tools=tools, conn_options=conn_options)
        self._retry_on_chunk_sent = False

    async def _run(self) -> None:
        provider = self._model.provider
        timeout = aiohttp.ClientTimeout(sock_connect=self._conn_options.timeout,
                                        sock_read=self._conn_options.timeout)
        try:
            async with self._model._client.post(self._model._endpoint, json=self._payload,
                                                timeout=timeout, allow_redirects=False) as response:
                self._model._check_response_status(response)
                if response.content_type != "text/event-stream":
                    raise APIStatusError(f"{provider} LLM did not return SSE", retryable=False)
                async with aclosing(_events(response.content)) as events:
                    await self._consume(events)
        except TimeoutError:
            raise APITimeoutError() from None
        except aiohttp.ClientError:
            raise APIConnectionError(f"{provider} LLM connection failed") from None
        except (TypeError, ValueError, KeyError, AttributeError):
            raise APIStatusError(f"Invalid {provider} LLM stream event", retryable=False) from None

    async def _consume(self, events: AsyncIterable[dict[str, Any]]) -> None:
        raise NotImplementedError
