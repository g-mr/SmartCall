"""Explicit deployment-owned registrations; no user-driven module imports."""

from ..llm.dashscope.generation.factory import DashScopeLLMFactory
from ..llm.deepseek.responses.factory import DeepSeekLLMFactory
from ..llm.openai.chat_completions.factory import OpenAILLMFactory
from ..llm.openai.responses.llm import OpenAIResponsesLLM
from ..stt.aliyun.nls.factory import AliyunSTTFactory
from ..stt.dashscope.fun_asr_realtime.factory import FunASRSTTFactory
from ..stt.dashscope.qwen_asr_realtime.factory import QwenASRSTTFactory
from ..tts.aliyun.nls.factory import AliyunTTSFactory
from ..tts.dashscope.cosyvoice.factory import CosyVoiceTTSFactory
from ..tts.dashscope.qwen_tts.factory import QwenTTSFactory
from ..tts.doubao.seed_tts.factory import DoubaoTTSFactory
from .registry import ProviderRegistry


def register_builtins(registry: ProviderRegistry, *, freeze: bool = True) -> None:
    entries = (
        ("stt", "aliyun", "nls", AliyunSTTFactory()),
        ("stt", "dashscope", "fun_asr_realtime", FunASRSTTFactory()),
        ("stt", "dashscope", "qwen_asr_realtime", QwenASRSTTFactory()),
        ("tts", "aliyun", "nls", AliyunTTSFactory()),
        ("tts", "doubao", "seed_tts", DoubaoTTSFactory()),
        ("tts", "dashscope", "qwen_tts", QwenTTSFactory()),
        ("tts", "dashscope", "cosyvoice", CosyVoiceTTSFactory()),
        ("llm", "openai", "chat_completions", OpenAILLMFactory()),
        ("llm", "openai", "responses", OpenAILLMFactory(OpenAIResponsesLLM)),
        ("llm", "dashscope", "generation", DashScopeLLMFactory()),
        ("llm", "dashscope", "chat_completions", OpenAILLMFactory()),
        ("llm", "deepseek", "responses", DeepSeekLLMFactory()),
    )
    for entry in entries:
        registry.register(*entry)
    if freeze:
        registry.freeze()
