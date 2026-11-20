package com.qidiangk.smart.voice.realtime.integration.livekit;

import cn.hutool.http.HttpRequest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import top.jpower.core.util.utils.Fc;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * LiveKit 服务端 Twirp JSON API 客户端，基于 Hutool HTTP 调用 RoomService 与 AgentDispatchService。
 *
 * @author mr.g
 */
@Slf4j
public class LiveKitClient {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    // RoomService（协议包 livekit）
    private static final String SVC_ROOM = "/twirp/livekit.RoomService/";
    private static final String SVC_DISPATCH = "/twirp/livekit.AgentDispatchService/";

    private final LiveKitProperties props;
    private final Transport transport;

    @Autowired
    public LiveKitClient(LiveKitProperties props) {
        this(props, new HutoolTransport(props.getApiTimeoutMs()));
    }

    /** 测试构造：注入 {@link Transport} 桩，绕过真实网络。 */
    LiveKitClient(LiveKitProperties props, Transport transport) {
        this.props = props;
        this.transport = transport;
    }

    // ─────────────────────────── RoomService ───────────────────────────

    /** CreateRoom（grant roomCreate）。返回含 room SID 的房间；SID 与名称一并绑定，禁止仅按名称判断归属（§6.1 L375）。 */
    public Room createRoom(String name, String metadata) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", name);
        body.put("empty_timeout", props.getRoomEmptyTimeoutSeconds());
        body.put("departure_timeout", props.getRoomDepartureTimeoutSeconds());
        if (Fc.isNotBlank(metadata)) {
            body.put("metadata", metadata);
        }
        JsonNode node = twirp(SVC_ROOM + "CreateRoom", roomCreateToken(), body);
        return new Room(text(node, "sid"), text(node, "name"));
    }

    /** ListRooms（grant roomList）。用于超时后对账已存在资源（§6.2 L388）。 */
    public List<Room> listRooms() {
        JsonNode node = twirp(SVC_ROOM + "ListRooms", roomListToken(), new LinkedHashMap<>());
        List<Room> rooms = new ArrayList<>();
        for (JsonNode r : node.path("rooms")) {
            rooms.add(new Room(text(r, "sid"), text(r, "name")));
        }
        return rooms;
    }

    /** ListParticipants（grant roomAdmin，限定房间）。核验 SIP participant／agent 是否在册。 */
    public List<Participant> listParticipants(String room) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("room", room);
        JsonNode node = twirp(SVC_ROOM + "ListParticipants", roomAdminToken(room), body);
        List<Participant> out = new ArrayList<>();
        for (JsonNode info : node.path("participants")) {
            out.add(new Participant(text(info, "sid"), text(info, "identity"), text(info, "name")));
        }
        return out;
    }

    /** RemoveParticipant（grant roomAdmin，限定房间）。释放已登记的 SIP peer leg（§7.4 L490）。 */
    public void removeParticipant(String room, String identity) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("room", room);
        body.put("identity", identity);
        twirp(SVC_ROOM + "RemoveParticipant", roomAdminToken(room), body);
    }

    /** DeleteRoom（grant roomCreate，§6.1 L374）。terminal close 幂等清理专属房间。 */
    public void deleteRoom(String room) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("room", room);
        twirp(SVC_ROOM + "DeleteRoom", roomCreateToken(), body);
    }

    // ─────────────────────────── AgentDispatchService ───────────────────────────

    /** CreateDispatch（grant roomAdmin，限定房间）。指定 worker（{@code agentName}），metadata 由 owner 构造（§6.2 L381）。 */
    public Dispatch createDispatch(String room, String metadata) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("room", room);
        body.put("agent_name", props.getAgentName());
        if (Fc.isNotBlank(metadata)) {
            body.put("metadata", metadata);
        }
        JsonNode node = twirp(SVC_DISPATCH + "CreateDispatch", roomAdminToken(room), body);
        return new Dispatch(text(node, "id"), text(node, "room"), node.path("state").asInt(0));
    }

    /** ListDispatch（grant roomAdmin，限定房间）。发现重复派发时只保留当前绑定（§6.2 L388）。 */
    public List<Dispatch> listDispatch(String room) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("room", room);
        JsonNode node = twirp(SVC_DISPATCH + "ListDispatch", roomAdminToken(room), body);
        List<Dispatch> out = new ArrayList<>();
        for (JsonNode d : node.path("dispatches")) {
            out.add(new Dispatch(text(d, "id"), text(d, "room"), d.path("state").asInt(0)));
        }
        return out;
    }

    /** DeleteDispatch（grant roomAdmin，限定房间）。清理旧 dispatch 以在原房间重派（§7.1 恢复表）。 */
    public void deleteDispatch(String room, String dispatchId) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("room", room);
        body.put("dispatch_id", dispatchId);
        twirp(SVC_DISPATCH + "DeleteDispatch", roomAdminToken(room), body);
    }

    // ─────────────────────────── 令牌 ───────────────────────────

    private String roomCreateToken() {
        return LiveKitAccessToken.roomCreate(props.getApiKey(), props.getApiSecret(), props.getAccessTokenTtlSeconds());
    }

    private String roomListToken() {
        return LiveKitAccessToken.roomList(props.getApiKey(), props.getApiSecret(), props.getAccessTokenTtlSeconds());
    }

    private String roomAdminToken(String room) {
        return LiveKitAccessToken.roomAdmin(props.getApiKey(), props.getApiSecret(), room, props.getAccessTokenTtlSeconds());
    }

    // ─────────────────────────── Twirp 调用 ───────────────────────────

    private JsonNode twirp(String path, String token, Map<String, Object> body) {
        if (Fc.isBlank(props.getUrl())) {
            throw new LiveKitException("LiveKit url 未配置，无法调用 " + path);
        }
        String url = stripTrailingSlash(props.getUrl()) + path;
        String resp;
        try {
            resp = transport.post(url, MAPPER.writeValueAsString(body), token);
        } catch (Exception e) {
            // 不回显 token／secret；仅记路径与异常摘要
            log.warn("[LiveKit] 调用失败: path={} err={}", path, e.toString());
            throw new LiveKitException("LiveKit 调用失败 " + path + ": " + e.getMessage(), e);
        }
        if (Fc.isBlank(resp)) {
            throw new LiveKitException("LiveKit 返回空响应: " + path);
        }
        JsonNode node;
        try {
            node = MAPPER.readTree(resp);
        } catch (Exception e) {
            throw new LiveKitException("LiveKit 响应非合法 JSON: " + path, e);
        }
        // Twirp 错误信封：{"code":"...","msg":"..."}（HTTP 非 2xx 时同样返回该结构）
        if (node.hasNonNull("code") && node.has("msg")) {
            String code = node.path("code").asText();
            String msg = node.path("msg").asText();
            log.warn("[LiveKit] Twirp 错误: path={} code={} msg={}", path, code, msg);
            throw new LiveKitException("LiveKit Twirp 错误 " + path + ": " + code + " " + msg);
        }
        return node;
    }

    private static String stripTrailingSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private static String text(JsonNode node, String field) {
        return node != null && node.hasNonNull(field) ? node.get(field).asText() : null;
    }

    // ─────────────────────────── 传输抽象 ───────────────────────────

    /** Twirp HTTP 传输单方法接口：POST JSON + Bearer 令牌，返回原始响应体。生产走 Hutool，测试注入桩。 */
    @FunctionalInterface
    public interface Transport {
        String post(String url, String jsonBody, String bearerToken) throws Exception;
    }

    /** 生产传输：复用 Hutool {@link HttpRequest}（与 RealtimeCommandRouter 同款），JSON body 时自动置 Content-Type。 */
    private static final class HutoolTransport implements Transport {
        private final int timeoutMs;

        HutoolTransport(int timeoutMs) {
            this.timeoutMs = timeoutMs;
        }

        @Override
        public String post(String url, String jsonBody, String bearerToken) {
            return HttpRequest.post(url)
                    .header("Authorization", "Bearer " + bearerToken)
                    .contentType("application/json")
                    .body(jsonBody)
                    .timeout(timeoutMs)
                    .execute()
                    .body();
        }
    }

    // ─────────────────────────── 结果记录 ───────────────────────────

    /** 房间：SID 是权威标识，name 是随机 SIP 安全标识（与 sessionId 分开，§6.1 L375）。 */
    public record Room(String sid, String name) {
    }

    /** 参与者：identity 用于精确识别 SIP peer／agent（禁止仅按名称判断，§6.1 L375）。 */
    public record Participant(String sid, String identity, String name) {
    }

    /** 派发：id 与 room 一并绑定，供重复派发对账与清理（§6.2 L388）。 */
    public record Dispatch(String id, String room, int state) {
    }

    /** LiveKit 调用异常（网络／Twirp 错误／配置缺失）；消息不含 apiSecret 或令牌。 */
    public static class LiveKitException extends RuntimeException {
        public LiveKitException(String message) {
            super(message);
        }

        public LiveKitException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
