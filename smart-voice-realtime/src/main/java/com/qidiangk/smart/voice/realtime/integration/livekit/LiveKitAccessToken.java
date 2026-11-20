package com.qidiangk.smart.voice.realtime.integration.livekit;

import com.qidiangk.smart.voice.realtime.remoteagent.Hs256Jwt;
import top.jpower.core.util.utils.Fc;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * LiveKit 服务端 API 访问令牌（HS256 JWT，方案 §6.1 L372-374）。基于 {@link Hs256Jwt} 纯 JDK 签发，claims 遵循
 * LiveKit 约定：{@code iss}=API Key、{@code exp}／{@code nbf} 秒级、{@code video}=最小必要 grant。
 * <p>
 * <b>grant 严格最小化</b>（§6.1 L374）：CreateRoom／DeleteRoom→{@code roomCreate}，ListRooms→{@code roomList}，
 * 参与者与派发操作→<b>限定房间</b>的 {@code roomAdmin}；<b>不构造不存在的 {@code agentDispatch} grant</b>。令牌仅覆盖单次
 * API 调用往返（短 TTL），不落日志（{@code apiSecret} 由 {@link LiveKitProperties} 持有、排除出 toString 之外）。
 *
 * @author mr.g
 */
public final class LiveKitAccessToken {

    private LiveKitAccessToken() {
    }

    /** {@code video.roomCreate}：CreateRoom／DeleteRoom。 */
    public static String roomCreate(String apiKey, String apiSecret, long ttlSeconds) {
        return sign(apiKey, apiSecret, ttlSeconds, grant("roomCreate", true, null));
    }

    /** {@code video.roomList}：ListRooms（不绑定具体房间）。 */
    public static String roomList(String apiKey, String apiSecret, long ttlSeconds) {
        return sign(apiKey, apiSecret, ttlSeconds, grant("roomList", true, null));
    }

    /** {@code video.roomAdmin} 限定 {@code room}：ListParticipants／RemoveParticipant／CreateDispatch／ListDispatch／DeleteDispatch。 */
    public static String roomAdmin(String apiKey, String apiSecret, String room, long ttlSeconds) {
        if (Fc.isBlank(room)) {
            throw new IllegalArgumentException("roomAdmin grant 必须限定具体房间名");
        }
        return sign(apiKey, apiSecret, ttlSeconds, grant("roomAdmin", true, room));
    }

    private static String sign(String apiKey, String apiSecret, long ttlSeconds, Map<String, Object> video) {
        if (Fc.isBlank(apiKey) || Fc.isBlank(apiSecret)) {
            throw new IllegalStateException("LiveKit apiKey／apiSecret 未配置，无法签发访问令牌");
        }
        if (ttlSeconds <= 0) {
            throw new IllegalArgumentException("访问令牌 TTL 必须为正");
        }
        long nowSec = System.currentTimeMillis() / 1000L;
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("iss", apiKey);
        claims.put("nbf", nowSec);
        claims.put("exp", nowSec + ttlSeconds);
        claims.put("video", video);
        return Hs256Jwt.sign(apiSecret, claims);
    }

    private static Map<String, Object> grant(String permission, boolean value, String room) {
        Map<String, Object> video = new LinkedHashMap<>();
        video.put(permission, value);
        if (room != null) {
            video.put("room", room);
        }
        return video;
    }
}
