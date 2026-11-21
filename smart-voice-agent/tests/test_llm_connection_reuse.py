import asyncio
import json
import unittest

from aiohttp import web
from livekit.agents import llm

from apps.llm.dashscope.generation.llm import DashScopeLLM


class LLMConnectionReuseTest(unittest.IsolatedAsyncioTestCase):
    async def test_completed_turn_reuses_connection_after_a_long_phone_pause(self):
        transports = []

        async def generate(request):
            transports.append(request.transport)
            await request.json()
            event = {
                "request_id": "local-test",
                "output": {"choices": [{
                    "finish_reason": "stop",
                    "message": {"role": "assistant", "content": "测试完成。"},
                }]},
            }
            return web.Response(
                text="data: " + json.dumps(event) + "\n\n",
                content_type="text/event-stream",
            )

        app = web.Application()
        app.router.add_post("/generation", generate)
        runner = web.AppRunner(app, access_log=None)
        await runner.setup()
        site = web.TCPSite(runner, "127.0.0.1", 0)
        await site.start()
        port = runner.addresses[0][1]
        model = DashScopeLLM(
            model="local-test", endpoint=f"http://127.0.0.1:{port}/generation",
            api_key="local-test", params={}, multimodal=False,
        )
        context = llm.ChatContext()
        context.add_message(role="user", content="测试")

        async def turn():
            chunks = []
            async with model.chat(chat_ctx=context) as stream:
                async for chunk in stream:
                    if chunk.delta and chunk.delta.content:
                        chunks.append(chunk.delta.content)
            self.assertEqual("".join(chunks), "测试完成。")

        try:
            await turn()
            # The previous connector closed idle connections after 15 seconds.
            await asyncio.sleep(16.2)
            await turn()
            self.assertEqual(len(transports), 2)
            self.assertIs(transports[0], transports[1])
        finally:
            await model.aclose()
            await runner.cleanup()


if __name__ == "__main__":
    unittest.main()
