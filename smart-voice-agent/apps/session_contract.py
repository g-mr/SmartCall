"""Java 权威会话快照的 v1 契约；不读取 env、不创建 SDK 或网络资源。

这里只校验跨语言结构。厂商能力、出站白名单及凭证有效期由两端接入层再次校验。
运行默认值属于 Java；所有通用行为参数必须在快照中显式给出。
"""

import json
import math
from typing import Annotated, Literal, Self, get_args, get_origin
from urllib.parse import urlsplit

from pydantic import (
    BaseModel, ConfigDict, Field, JsonValue, SecretStr, ValidationError,
    field_validator, model_validator,
)

Identifier = Annotated[str, Field(min_length=1, max_length=128, pattern=r"^[A-Za-z0-9_.:-]+$")]
PositiveInt = Annotated[int, Field(gt=0)]
NonNegativeInt = Annotated[int, Field(ge=0)]
_SAFE_FIELDS: set[str] = set()


class ContractModel(BaseModel):
    model_config = ConfigDict(
        strict=True, extra="forbid", frozen=True, allow_inf_nan=False,
        hide_input_in_errors=True,
    )

    @classmethod
    def __pydantic_init_subclass__(cls, **kwargs) -> None:
        super().__pydantic_init_subclass__(**kwargs)
        _SAFE_FIELDS.update(cls.model_fields)

    @model_validator(mode="before")
    @classmethod
    def strict_literals_and_json(cls, value):
        if isinstance(value, dict):
            value = dict(value)
            for name, field in cls.model_fields.items():
                # JSON 数组进入前置校验后成为 list，只对声明为 tuple 的字段冻结容器。
                if get_origin(field.annotation) is tuple and isinstance(value.get(name), list):
                    value[name] = tuple(value[name])
                if name in value and get_origin(field.annotation) is Literal:
                    # Pydantic 的 Literal[1] 会接受 True／1.0；协议版本与格式必须类型一致。
                    if not any(type(value[name]) is type(item) and value[name] == item
                               for item in get_args(field.annotation)):
                        raise ValueError("literal_type_mismatch")
        pending = [value]
        while pending:
            item = pending.pop()
            if isinstance(item, float) and not math.isfinite(item):
                raise ValueError("non_finite_json_number")
            if isinstance(item, dict):
                pending.extend(item.values())
            elif isinstance(item, (list, tuple)):
                pending.extend(item)
        return value

    @field_validator("*", mode="after")
    @classmethod
    def reject_masked_secret(cls, value):
        if isinstance(value, SecretStr):
            raw = value.get_secret_value().strip()
            if not raw or set(raw) <= {"*", "•"} or raw.lower() in ("<redacted>", "[redacted]"):
                raise ValueError("masked_or_empty_credential")
        return value


class ContractViolation(ValueError):
    """边界只暴露字段路径与错误码，禁止回显含凭证的原始输入。"""

    def __init__(self, issues: tuple[tuple[str, str], ...]):
        self.issues = issues
        super().__init__("; ".join(f"{path}: {code}" for path, code in issues))


def validation_issues(error: ValidationError) -> tuple[tuple[str, str], ...]:
    # 未知字段名也可能来自不可信输入；不将它拼进日志路径。
    return tuple((".".join(str(part) if isinstance(part, int) or part in _SAFE_FIELDS else "<field>" for part in
                           (item["loc"][:-1] if item["type"] == "extra_forbidden" else item["loc"])),
                  item["type"])
                 for item in error.errors(include_url=False, include_context=False, include_input=False))


class AudioFormat(ContractModel):
    sampleRate: Literal[8000, 16000, 24000, 48000]
    channels: Literal[1]
    encoding: Literal["s16le"]


class AudioConfig(ContractModel):
    input: AudioFormat
    output: AudioFormat

    @model_validator(mode="after")
    def phone_input(self) -> Self:
        if self.input.sampleRate != 8000:
            raise ValueError("phone_input_rate")
        if self.output.sampleRate != 8000:
            raise ValueError("phone_output_rate")
        return self


class NoAuth(ContractModel):
    """Explicit no-auth configuration for private speech endpoints."""

    type: Literal["none"]


class ApiKeyAuth(ContractModel):
    type: Literal["api_key"]
    api_key: SecretStr = Field(repr=False, min_length=1)


class AliyunAkAuth(ContractModel):
    type: Literal["aliyun_ak"]
    ak_id: SecretStr = Field(repr=False, min_length=1)
    ak_secret: SecretStr = Field(repr=False, min_length=1)
    appkey: SecretStr = Field(repr=False, min_length=1)
    token_endpoint: str = Field(repr=False, min_length=1)
    region: Identifier

    @field_validator("token_endpoint")
    @classmethod
    def secure_token_endpoint(cls, value: str) -> str:
        return validate_endpoint(value, token=True)


class AliyunTokenAuth(ContractModel):
    type: Literal["aliyun_token"]
    token: SecretStr = Field(repr=False, min_length=1)
    expires_at: PositiveInt
    appkey: SecretStr = Field(repr=False, min_length=1)


class DoubaoAuth(ContractModel):
    type: Literal["doubao_app"]
    app_id: SecretStr = Field(repr=False, min_length=1)
    access_token: SecretStr = Field(repr=False, min_length=1)


class CustomAuth(ContractModel):
    """扩展认证由插件解释；凭证集中为 SecretStr，公共层不识别厂商字段。"""

    type: Literal["custom"]
    scheme: Identifier
    credentials: dict[str, SecretStr] = Field(repr=False)
    options: dict[str, JsonValue] = Field(default_factory=dict, repr=False)

    @model_validator(mode="after")
    def extension_only(self) -> Self:
        if self.scheme in {"none", "api_key", "aliyun_ak", "aliyun_token", "doubao_app"}:
            raise ValueError("builtin_auth_requires_builtin_schema")
        for value in self.credentials.values():
            self.reject_masked_secret(value)
        return self


Auth = Annotated[NoAuth | ApiKeyAuth | AliyunAkAuth | AliyunTokenAuth | DoubaoAuth | CustomAuth,
                 Field(discriminator="type")]


def validate_endpoint(value: str, *, token: bool = False) -> str:
    try:
        parsed = urlsplit(value)
        allowed = ("https",) if token else ("https", "wss", "http", "ws")
        if (parsed.scheme not in allowed or not parsed.hostname or parsed.username
                or parsed.password or parsed.query or parsed.fragment or not parsed.port and value.endswith(":")):
            raise ValueError("endpoint_shape")
    except ValueError:
        raise ValueError("endpoint_shape") from None
    return value


class ModelConfig(ContractModel):
    provider: Identifier
    # Optional only for snapshots issued before adapter routing was introduced.
    adapter: Identifier | None = None
    model: Annotated[str, Field(min_length=1, max_length=256)]
    endpoint: str = Field(repr=False, min_length=1)
    auth: Auth = Field(repr=False)
    params: dict[str, JsonValue] = Field(repr=False)
    voice: str | None = Field(default=None, min_length=1, max_length=499)

    @field_validator("endpoint")
    @classmethod
    def endpoint_shape(cls, value: str) -> str:
        return validate_endpoint(value)


class IdleConfig(ContractModel):
    timeout_ms: NonNegativeInt
    hangup_count: NonNegativeInt
    prompt: str = Field(repr=False)
    hangup_text: str = Field(repr=False)


class VadConfig(ContractModel):
    threshold: Annotated[float, Field(ge=0, le=1)]
    deactivation_threshold: Annotated[float, Field(gt=0, lt=1)]
    silence_duration_ms: PositiveInt
    min_speech_duration_ms: PositiveInt
    prefix_padding_ms: NonNegativeInt


class EndpointingConfig(ContractModel):
    mode: Literal["fixed"]
    detector: Literal["multilingual", "vad", "stt"]
    min_delay_ms: NonNegativeInt
    max_delay_ms: PositiveInt

    @model_validator(mode="after")
    def delay_order(self) -> Self:
        if self.min_delay_ms > self.max_delay_ms:
            raise ValueError("endpoint_delay_order")
        return self


class InterruptionConfig(ContractModel):
    enabled: bool
    mode: Literal["vad"]
    min_duration_ms: NonNegativeInt
    min_words: NonNegativeInt
    false_interruption_timeout_ms: PositiveInt
    resume_false_interruption: bool


class AecConfig(ContractModel):
    enabled: bool
    delay_ms: NonNegativeInt
    noise_suppression: bool
    high_pass: bool
    warmup_ms: NonNegativeInt


class TextProcessingConfig(ContractModel):
    transliterate_numbers: bool
    backchannel_words: tuple[str, ...]


class GreetingTimingConfig(ContractModel):
    silence_ms: NonNegativeInt
    media_stable_ms: NonNegativeInt


class PreemptiveConfig(ContractModel):
    enabled: bool
    preemptive_tts: bool
    max_speech_duration_ms: PositiveInt
    max_retries: Annotated[int, Field(ge=1, le=3)]
    candidate_ttl_ms: Annotated[int, Field(gt=0, le=10000)]
    max_unaccepted_bytes: Annotated[int, Field(gt=0, le=65536)]

    @model_validator(mode="after")
    def tts_requires_generation(self) -> Self:
        if self.preemptive_tts and not self.enabled:
            raise ValueError("preemptive_tts_without_generation")
        return self


class SpeakerGateConfig(ContractModel):
    enabled: bool = True
    threshold: Annotated[float, Field(gt=0, lt=1)] = 0.52
    window_ms: Literal[1000] = 1000
    enroll_min_ms: Annotated[int, Field(ge=1000, le=3000)] = 1000
    enroll_quality_cos: Annotated[float, Field(gt=0, lt=1)] = 0.55
    unlock_cos: Annotated[float, Field(gt=0, lt=1)] = 0.45
    unlock_count: PositiveInt = 3


class RuntimeConfig(ContractModel):
    idle: IdleConfig
    vad: VadConfig
    endpointing: EndpointingConfig
    interruption: InterruptionConfig
    aec: AecConfig
    text_processing: TextProcessingConfig
    greeting_timing: GreetingTimingConfig
    preemptive: PreemptiveConfig
    speaker_gate: SpeakerGateConfig = SpeakerGateConfig()


class FunctionDefinition(ContractModel):
    type: Literal["function"]
    name: Annotated[str, Field(min_length=1, max_length=64, pattern=r"^[a-zA-Z0-9_-]+$")]
    description: str = Field(repr=False, max_length=4096)
    parameters: dict[str, JsonValue] = Field(repr=False)

    @field_validator("parameters")
    @classmethod
    def object_schema(cls, value: dict[str, JsonValue]) -> dict[str, JsonValue]:
        if value.get("type") != "object":
            raise ValueError("tool_parameters_object_required")
        return value


class FunctionChoice(ContractModel):
    type: Literal["function"]
    name: Identifier


class SessionConfig(ContractModel):
    schemaVersion: Literal[1]
    snapshotId: Identifier
    provider: Identifier
    instructions: str = Field(repr=False)
    greeting: str = Field(repr=False)
    resume_answered_text: str = Field(repr=False)
    resume_unanswered_text: str = Field(repr=False)
    runtime: RuntimeConfig
    audio: AudioConfig
    realtime: ModelConfig | None = Field(default=None, repr=False)
    stt: ModelConfig | None = Field(default=None, repr=False)
    llm: ModelConfig | None = Field(default=None, repr=False)
    tts: ModelConfig | None = Field(default=None, repr=False)
    tools: tuple[FunctionDefinition, ...] = Field(repr=False)
    toolChoice: Literal["auto", "none", "required"] | FunctionChoice

    @model_validator(mode="after")
    def slots_and_tools(self) -> Self:
        if self.provider == "customize":
            if self.realtime is not None or any(m is None for m in (self.stt, self.llm, self.tts)):
                raise ValueError("customize_requires_stt_llm_tts")
            if not 0 < self.runtime.vad.threshold < 1:
                raise ValueError("customize_vad_threshold")
        elif (self.realtime is None or self.realtime.provider != self.provider
              or any(m is not None for m in (self.stt, self.llm, self.tts))):
            raise ValueError("realtime_requires_single_matching_slot")
        for config in (self.stt, self.llm):
            if config and config.voice is not None:
                raise ValueError("voice_parameters_require_audio_output_slot")
        names = [tool.name for tool in self.tools]
        if len(names) != len(set(names)):
            raise ValueError("duplicate_tool_name")
        if ((self.toolChoice == "required" and not names)
                or (isinstance(self.toolChoice, FunctionChoice) and self.toolChoice.name not in names)):
            raise ValueError("tool_choice_not_registered")
        return self


def load_contract_json(data: str | bytes, *, max_bytes: int = 1024 * 1024):
    if len(data.encode("utf-8") if isinstance(data, str) else data) > max_bytes:
        raise ContractViolation((("message", "too_large"),))

    def unique_object(pairs):
        value = {}
        for key, item in pairs:
            if key in value:
                raise ContractViolation((("message", "duplicate_key"),))
            value[key] = item
        return value

    try:
        return json.loads(data, object_pairs_hook=unique_object)
    except ContractViolation:
        raise
    except (ValueError, UnicodeError, RecursionError):
        raise ContractViolation((("message", "invalid_json"),)) from None


def parse_session_config(data: str | bytes) -> SessionConfig:
    try:
        return SessionConfig.model_validate(load_contract_json(data))
    except ValidationError as error:
        raise ContractViolation(validation_issues(error)) from None
