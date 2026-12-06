package com.qidiangk.smart.voice.realtime.model;

import com.qidiangk.smart.voice.realtime.SessionEvent;
import com.qidiangk.smart.voice.realtime.SessionEvent.*;
import com.qidiangk.smart.voice.realtime.function.FunctionCallRequest;

import java.util.ArrayDeque;
import java.util.function.Consumer;

/** connect 期间暂存事件；绑定与状态复位完成后按原序交给指定代次，不泄露半成品连接。 */
public final class PreparedModelListener implements RealtimeSessionListener, AutoCloseable {
    private final Consumer<SessionEvent> target;
    private final ArrayDeque<SessionEvent> pending = new ArrayDeque<>();
    private boolean active;
    private boolean closed;
    private int pendingBytes;

    public PreparedModelListener(Consumer<SessionEvent> target) { this.target = target; }

    private synchronized void send(SessionEvent event) {
        if (closed) { return; }
        if (active) { target.accept(event); return; }
        int bytes = event instanceof BotAudio audio ? audio.pcm().length : 0;
        if (pending.size() >= 256 || bytes > 1_048_576 - pendingBytes) {
            close();
            target.accept(new ModelError("启动事件缓冲超限"));
            return;
        }
        pendingBytes += bytes;
        pending.addLast(event);
    }

    public synchronized void activate(SessionEvent first) {
        if (closed) { throw new IllegalStateException("模型启动已取消"); }
        if (active) { return; }
        if (first != null) { target.accept(first); }
        pending.forEach(target);
        pending.clear();
        pendingBytes = 0;
        active = true;
    }

    @Override public synchronized void close() { closed = true; pending.clear(); pendingBytes = 0; }
    @Override public void onUserSpeechStarted() { send(new UserSpeechStarted()); }
    @Override public void onUserSpeechStarted(long audioStartMs) { send(new UserSpeechStarted(audioStartMs)); }
    @Override public void onUserSpeechStopped() { send(new UserSpeechStopped()); }
    @Override public void onUserTranscript(String text) { send(new UserTranscript(text)); }
    @Override public void onUserFinal(String reqId, String utteranceId, String text) { send(new UserFinal(reqId, utteranceId, text)); }
    @Override public void onResponseCreated() { send(new ResponseCreated(null, null, null, false)); }
    @Override public void onResponseCreated(String reqId, String responseId, String utteranceId, boolean system) { send(new ResponseCreated(reqId, responseId, utteranceId, system)); }
    @Override public void onSessionConfigured(Integer rate) { send(new SessionConfigured(rate)); }
    @Override public void onBotAudio(byte[] pcm) { if (pcm != null) { send(new BotAudio(pcm.clone())); } }
    @Override public void onBotAudioDone() { onBotAudioDone(null); }
    @Override public void onBotAudioDone(String responseId) { send(new BotAudioDone(responseId)); }
    @Override public void onBotTranscript(String text) { onBotTranscript(null, text); }
    @Override public void onBotTranscript(String responseId, String text) { send(new BotTranscript(responseId, text)); }
    @Override public void onResponseDone(boolean truncated) { onResponseDone(null, truncated); }
    @Override public void onResponseDone(String responseId, boolean truncated) { send(new ResponseDone(responseId, truncated)); }
    @Override public void onFunctionCall(FunctionCallRequest request) {
        if (request != null) {
            send(new FunctionCall(new FunctionCallRequest().setCallId(request.getCallId())
                    .setName(request.getName()).setArguments(request.getArguments())));
        }
    }
    @Override public void onError(String message) { send(new ModelError(message)); }
    @Override public void onReconnectRequired(String reason) { send(new ModelError(reason, true)); }
    @Override public void afterDispatch(Runnable action) { send(new ModelEventsHandled(action)); }
    @Override public void onClosed(int code, String reason) { send(new ModelClosed(code, reason)); }
}
