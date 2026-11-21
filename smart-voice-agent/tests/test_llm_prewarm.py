import json
import unittest

from aiohttp import web
from livekit.agents import APIStatusError, llm

from apps.llm.dashscope.generation.factory import DashScopeLLMFactory
from apps.llm.dashscope.generation.llm import DashScopeLLM


class LLMPrewarmTest(unittest.IsolatedAsyncioTestCase):
    async def asyncSetUp(self):
        self.requests = []
        self.head_status = 400
        async def generate(request):
            self.requests.append((request.method, request.transport))
            if request.method == "HEAD":
                return web.Response(status=self.head_status, headers={"Content-Length": "0"})
            event = {"request_id": "local-test", "output": {"choices": [{
                "finish_reason": "stop", "message": {"role": "assistant", "content": "完成。"},
            }]}}
            return web.Response(text="data: " + json.dumps(event) + "\n\n",
                                content_type="text/event-stream")
        app = web.Application()
        app.router.add_route("*", "/generation", generate)
        self.runner = web.AppRunner(app, access_log=None)
        await self.runner.setup()
        await web.TCPSite(self.runner, "127.0.0.1", 0).start()
        port = self.runner.addresses[0][1]
        self.model = DashScopeLLM(
            model="local-test", endpoint=f"http://127.0.0.1:{port}/generation",
            api_key="local-test", params={}, multimodal=False,
        )

    async def asyncTearDown(self):
        await self.model.aclose()
        await self.runner.cleanup()

    async def test_first_generation_reuses_head_connection_without_a_warmup_completion(self):
        await DashScopeLLMFactory().prewarm(self.model)
        self.assertEqual([method for method, _ in self.requests], ["HEAD"])
        context = llm.ChatContext()
        context.add_message(role="user", content="测试")
        async with self.model.chat(chat_ctx=context) as stream:
            text = "".join([chunk.delta.content async for chunk in stream
                            if chunk.delta and chunk.delta.content])
        self.assertEqual(text, "完成。")
        self.assertEqual([method for method, _ in self.requests], ["HEAD", "POST"])
        self.assertIs(self.requests[0][1], self.requests[1][1])

    async def test_prewarm_does_not_hide_authentication_failure(self):
        self.head_status = 401
        with self.assertRaises(APIStatusError):
            await DashScopeLLMFactory().prewarm(self.model)
