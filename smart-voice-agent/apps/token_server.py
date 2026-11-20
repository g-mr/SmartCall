"""【DEBUG-ONLY】浏览器体验页令牌服务：签发 LiveKit 进房令牌 + 挂静态体验页。

⚠️ 仅供本地/开发联调：给浏览器体验页（web/index.html）签发进房令牌，方便手工
   连房间听 agent 说话。**不进入生产呼叫控制链**——生产通话由 Java owner 权威派发、
   经控制通道下发会话快照，令牌与房间归属均由 Java 侧管理，本服务不参与。
   生产 compose **不启动**本服务（§6.5 L440-441）。

接口：
  GET /api/token?room=xxx  -> {token, url, identity}  接入令牌
  GET /                    -> 静态体验页（web/index.html，目录存在时）

监听地址/端口读部署 env（TOKEN_SERVER_HOST/PORT，默认 127.0.0.1:8080），不经
config.py（config 只保留生产部署级读取）；LiveKit 服务器与凭证复用 config 的
LIVEKIT_URL/API_KEY/API_SECRET。
"""

from __future__ import annotations

import os
import uuid
from pathlib import Path

import uvicorn
from fastapi import FastAPI, Query
from fastapi.staticfiles import StaticFiles
from livekit import api

from . import config
from .logging_utils import logger, setup_logging

# 静态体验页目录：相对本文件定位到 smart-voice/smart-voice-agent/web（不依赖 config，避免死引用）
_WEB_DIR = Path(__file__).resolve().parent.parent / "web"

app = FastAPI(title="SmartCall Token Server (DEBUG-ONLY)")


@app.get("/api/token")
async def create_token(room: str = Query(default="voice-demo")) -> dict[str, str]:
    """给浏览器签发进房令牌；identity 随机，互不冲突。"""
    identity = f"web-{uuid.uuid4().hex[:8]}"
    token = (
        api.AccessToken(config.LIVEKIT_API_KEY, config.LIVEKIT_API_SECRET)
        .with_identity(identity)
        .with_name("网页访客")
        .with_grants(api.VideoGrants(room_join=True, room=room))
        .to_jwt()
    )
    logger.info("【令牌】签发成功：room=%s identity=%s", room, identity)
    return {"token": token, "url": config.LIVEKIT_URL, "identity": identity}


# 静态页挂在根路径（放在路由声明之后，避免盖住 /api/*）；
# 开发机可能没有 web 目录，此时只提供 /api/token 接口
if _WEB_DIR.is_dir():
    app.mount("/", StaticFiles(directory=str(_WEB_DIR), html=True), name="web")
else:
    logger.warning("未找到静态页目录 %s，仅提供 /api/token 接口", _WEB_DIR)


if __name__ == "__main__":
    setup_logging()
    host = os.getenv("TOKEN_SERVER_HOST", "127.0.0.1")
    port = int(os.getenv("TOKEN_SERVER_PORT", "8080"))
    logger.info("【体验页·DEBUG】http://%s:%d （LiveKit：%s）", host, port, config.LIVEKIT_URL)
    uvicorn.run(app, host=host, port=port)
