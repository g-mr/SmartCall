"""customize WSS v1 的消息／PCM 结构；不包含连接、鉴权或业务执行。

消息结构通过不等于获得授权；owner／epoch／seq／FSM 检查由控制通道实施。
通过 CONTROL_MESSAGE.json_schema() 导出与 Java 对账的 JSON Schema。
"""

import struct
from typing import Annotated, Literal, Self

from pydantic import Field, JsonValue, SecretStr, TypeAdapter, ValidationError, model_validator

from apps.session_contract import (
    AudioFormat, ContractModel, ContractViolation, FunctionChoice, FunctionDefinition,
    Identifier, NonNegativeInt, PositiveInt, SessionConfig, load_contract_json, validation_issues,
)

MAX_CONTROL_BYTES = 1024 * 1024
MAX_PCM_BYTES = 16 * 1024
_PCM_HEADER = struct.Struct(">QII")


class Envelope(ContractModel):
    protocolVersion: Literal[1]
    sessionId: Identifier
    generation: PositiveInt
    epoch: PositiveInt
    seq: PositiveInt
    messageId: Identifier


class Hello(Envelope):
    type: Literal["session.hello"]
    config: SessionConfig = Field(repr=False)
    reconnectToken: SecretStr = Field(repr=False, min_length=1)


class ContextItem(ContractModel):
    itemId: Identifier
    role: Literal["user", "assistant", "tool"]
    kind: Literal["message", "function_call", "function_result", "business_instruction"]
    text: str = Field(repr=False)
    interrupted: bool | None = None
    generatedText: str | None = Field(default=None, repr=False)
    callId: Identifier | None = None
    commandId: Identifier | None = None
    responseId: Identifier | None = None
    name: Identifier | None = None
    arguments: dict[str, JsonValue] | None = Field(default=None, repr=False)

    @model_validator(mode="after")
    def correlation(self) -> Self:
        if self.kind in ("function_call", "function_result") and self.callId is None:
            raise ValueError("context_call_id_required")
        if self.kind == "function_call" and (self.name is None or self.arguments is None):
            raise ValueError("context_function_required")
        if self.kind == "business_instruction" and self.commandId is None:
            raise ValueError("context_command_id_required")
        return self


class CommandResult(ContractModel):
    commandId: Identifier
    status: Literal["accepted", "completed", "failed"]
    reasonCode: Identifier | None = None


class AudioWatermark(ContractModel):
    """owner 回告某一路音频流的收包水位（§6.4 L411 重连补块对账）。

    ``chunks`` 是 owner 实收的去重后块数；WS over TCP 保序，故水位之前不可能有空洞，
    只需补发 ``chunkSeq >= chunks`` 的尾部块。
    """

    streamId: Annotated[int, Field(gt=0, le=2**64 - 1)]
    chunks: NonNegativeInt


class Resync(Envelope):
    type: Literal["session.resync"]
    snapshotId: Identifier
    phase: Literal["preparing", "conversing", "transferring", "human", "resuming", "closing", "terminated"]
    upSeq: NonNegativeInt
    downSeq: NonNegativeInt
    contextVersion: NonNegativeInt
    context: tuple[ContextItem, ...] = Field(repr=False)
    commands: tuple[CommandResult, ...]
    playbackResponseId: Identifier | None
    playbackGate: Literal["hold", "release", "discard"]
    #: 在途音频段水位（§6.4 L411）：缺省空表兼容不发该字段的旧 owner（此时无从补块，
    #: 缺口由 ``audio.end`` 对账如实标记，§6.4 L414）。
    audioWatermarks: tuple[AudioWatermark, ...] = ()
    reconnectToken: SecretStr = Field(repr=False, min_length=1)


class Token(Envelope):
    type: Literal["session.token"]
    reconnectToken: SecretStr = Field(repr=False, min_length=1)


class Prepared(Envelope):
    type: Literal["session.prepared"]
    snapshotId: Identifier
    roomSid: Identifier
    agentIdentity: Identifier
    audioSocketUuid: Identifier
    audioSocketHost: Annotated[str, Field(pattern=r"^[A-Za-z0-9][A-Za-z0-9.-]{0,252}$")]
    audioSocketPort: Annotated[int, Field(gt=0, le=65535)]


class MediaReady(Envelope):
    type: Literal["session.media_ready"]
    snapshotId: Identifier
    roomSid: Identifier
    audioSocketUuid: Identifier


class SessionAck(Envelope):
    type: Literal["session.ack"]
    ackSeq: NonNegativeInt


class CommandAck(Envelope):
    type: Literal["command.ack"]
    commandId: Identifier
    status: Literal["accepted", "completed", "failed"]
    reasonCode: Identifier | None = None


class UserFinal(Envelope):
    type: Literal["turn.user_final"]
    reqId: Identifier
    utteranceId: Identifier
    snapshotId: Identifier
    inputRevision: NonNegativeInt
    text: str = Field(repr=False, max_length=65536)


class TurnDecision(Envelope):
    type: Literal["turn.decision"]
    reqId: Identifier
    utteranceId: Identifier
    snapshotId: Identifier
    decision: Literal["pass", "claimed", "holding"]


class SpeechEvent(Envelope):
    type: Literal["user.speech_started", "user.speech_stopped", "user.backchannel"]
    utteranceId: Identifier


class DtmfEvent(Envelope):
    type: Literal["media.dtmf"]
    digit: Annotated[str, Field(min_length=1, max_length=1)]


class ResponseCreated(Envelope):
    type: Literal["response.created"]
    reqId: Identifier
    responseId: Identifier
    utteranceId: Identifier | None
    snapshotId: Identifier
    system: bool
    attemptId: Identifier | None = None


class ResponseAccepted(Envelope):
    type: Literal["response.accepted"]
    reqId: Identifier
    responseId: Identifier
    snapshotId: Identifier
    accepted: bool
    turnSeq: NonNegativeInt
    gate: Literal["hold", "release", "discard"]
    reasonCode: Identifier | None = None

    @model_validator(mode="after")
    def rejected_is_discarded(self) -> Self:
        if not self.accepted and self.gate != "discard":
            raise ValueError("rejected_response_must_discard")
        return self


class ResponseEvent(Envelope):
    type: Literal["response.done", "playback.started", "playback.finished"]
    responseId: Identifier
    snapshotId: Identifier
    turnSeq: NonNegativeInt
    status: Literal["completed", "interrupted", "failed"]


class BotTranscript(Envelope):
    type: Literal["bot.transcript"]
    responseId: Identifier
    snapshotId: Identifier
    turnSeq: NonNegativeInt
    text: str = Field(repr=False, max_length=65536)
    final: bool


class FunctionCall(Envelope):
    type: Literal["function.call"]
    reqId: Identifier
    utteranceId: Identifier
    responseId: Identifier
    snapshotId: Identifier
    callId: Identifier
    name: Identifier
    arguments: dict[str, JsonValue] = Field(repr=False)


class FunctionResult(Envelope):
    type: Literal["cmd.function_result"]
    commandId: Identifier
    utteranceId: Identifier
    responseId: Identifier
    snapshotId: Identifier
    callId: Identifier
    output: str = Field(repr=False)
    triggerResponse: bool


class Speak(Envelope):
    type: Literal["cmd.speak_text", "cmd.speak_instruction", "cmd.start_conversation"]
    commandId: Identifier
    responseId: Identifier
    snapshotId: Identifier
    system: Literal[True]
    timing: Literal["immediate", "after_playback"]
    allowInterruptions: bool = True
    text: str = Field(repr=False)


class CancelResponse(Envelope):
    type: Literal["cmd.cancel_response"]
    commandId: Identifier
    snapshotId: Identifier
    utteranceId: Identifier | None
    responseId: Identifier | None

    @model_validator(mode="after")
    def target(self) -> Self:
        if self.utteranceId is None and self.responseId is None:
            raise ValueError("cancel_target_required")
        return self


class PlaybackGate(Envelope):
    type: Literal["cmd.playback_gate"]
    commandId: Identifier
    snapshotId: Identifier
    utteranceId: Identifier
    responseId: Identifier | None
    gateVersion: PositiveInt
    gate: Literal["hold", "release", "discard"]


class ConfigUpdate(Envelope):
    type: Literal["cmd.config_update"]
    commandId: Identifier
    expectedSnapshotId: Identifier
    snapshotId: Identifier
    instructions: str = Field(repr=False)
    tools: tuple[FunctionDefinition, ...] = Field(repr=False)
    toolChoice: Literal["auto", "none", "required"] | FunctionChoice


class SuspendClose(Envelope):
    type: Literal["cmd.suspend", "cmd.close"]
    commandId: Identifier
    reasonCode: Identifier


class Collecting(Envelope):
    """收号状态同步：收号期间屏蔽本地 barge-in/预飞/轮次提交。"""

    type: Literal["cmd.collecting"]
    collecting: bool


class Resume(Envelope):
    type: Literal["cmd.resume"]
    commandId: Identifier
    nextGeneration: PositiveInt
    snapshotId: Identifier
    #: 已确认上下文版本与按序回放的条目（§6.4 L417-418）。缺省值兼容不下发该二字段的旧 owner：
    #: 此时无从恢复，新 agent 以空记忆承接（由 Java 侧日志如实暴露，从不假装已恢复）。
    contextVersion: NonNegativeInt = 0
    context: tuple[ContextItem, ...] = Field(default=(), repr=False)

    @model_validator(mode="after")
    def increasing_generation(self) -> Self:
        if self.nextGeneration != self.generation + 1:
            raise ValueError("resume_generation_step")
        return self


class ContextDelta(Envelope):
    type: Literal["context.delta"]
    reqId: Identifier
    snapshotId: Identifier
    baseVersion: NonNegativeInt
    contextVersion: PositiveInt
    items: tuple[ContextItem, ...] = Field(repr=False)

    @model_validator(mode="after")
    def version_step(self) -> Self:
        if self.contextVersion != self.baseVersion + 1:
            raise ValueError("context_version_step")
        return self


class ErrorClosed(Envelope):
    type: Literal["session.error", "session.closed"]
    reasonCode: Identifier


class AudioStart(Envelope):
    type: Literal["audio.start"]
    streamId: Annotated[int, Field(gt=0, le=2**64 - 1)]
    direction: Literal["user", "bot"]
    utteranceId: Identifier | None
    responseId: Identifier | None
    turnSeq: NonNegativeInt
    format: AudioFormat
    segmentSeq: NonNegativeInt

    @model_validator(mode="after")
    def direction_correlation(self) -> Self:
        if ((self.direction == "user" and (self.utteranceId is None or self.responseId is not None))
                or (self.direction == "bot" and self.responseId is None)):
            raise ValueError("audio_correlation")
        return self


class AudioEnd(Envelope):
    type: Literal["audio.end"]
    streamId: Annotated[int, Field(gt=0, le=2**64 - 1)]
    chunks: NonNegativeInt
    bytes: NonNegativeInt
    sha256: Annotated[str, Field(pattern=r"^[0-9a-f]{64}$")]


ControlMessage = Annotated[
    Hello | Resync | Token | Prepared | MediaReady | SessionAck | CommandAck
    | UserFinal | TurnDecision | SpeechEvent | ResponseCreated | ResponseAccepted
    | ResponseEvent | BotTranscript | FunctionCall | FunctionResult | Speak
    | CancelResponse | PlaybackGate | ConfigUpdate | SuspendClose | Resume
    | ContextDelta | ErrorClosed | AudioStart | AudioEnd | DtmfEvent | Collecting,
    Field(discriminator="type"),
]
CONTROL_MESSAGE = TypeAdapter(ControlMessage)


def parse_control_message(data: str | bytes) -> ControlMessage:
    try:
        return CONTROL_MESSAGE.validate_python(load_contract_json(data, max_bytes=MAX_CONTROL_BYTES))
    except ValidationError as error:
        raise ContractViolation(validation_issues(error)) from None


def encode_pcm_frame(stream_id: int, chunk_seq: int, pcm: bytes) -> bytes:
    if (type(stream_id) is not int or not 0 < stream_id < 2**64
            or type(chunk_seq) is not int or not 0 <= chunk_seq < 2**32
            or not 0 < len(pcm) <= MAX_PCM_BYTES or len(pcm) % 2):
        raise ContractViolation((("pcm", "invalid_frame"),))
    return _PCM_HEADER.pack(stream_id, chunk_seq, len(pcm)) + pcm


def decode_pcm_frame(data: bytes) -> tuple[int, int, bytes]:
    if not _PCM_HEADER.size < len(data) <= _PCM_HEADER.size + MAX_PCM_BYTES:
        raise ContractViolation((("pcm", "invalid_frame_length"),))
    stream_id, chunk_seq, size = _PCM_HEADER.unpack_from(data)
    if not stream_id or size != len(data) - _PCM_HEADER.size or size % 2:
        raise ContractViolation((("pcm", "invalid_frame_header"),))
    return stream_id, chunk_seq, data[_PCM_HEADER.size:]
