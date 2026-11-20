package com.qidiangk.smart.voice.realtime.remoteagent;

import top.jpower.core.util.utils.Fc;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * WS 控制通道短时令牌签发与校验（方案 §6.3 L401-402）。基于 {@link Hs256Jwt} 纯 JDK HS256，两类令牌：
 * <ul>
 *   <li><b>bootstrap</b>：owner 在派发时用<b>部署级服务签名密钥</b>签发，claims
 *       {@code type=bootstrap／protocolVersion／sessionId／owner／bootId／exp}，默认 TTL 60s，经
 *       {@code Authorization} header 发送（URL 不携带）。签名密钥是 Java 部署属性、<b>不下发 Python</b>，Python 只回呈不自签。</li>
 *   <li><b>reconnect</b>：hello／每次成功 resync 下发，claims 追加 {@code epoch}，TTL 覆盖本通且<b>不超过</b>
 *       Asterisk 绝对时长上限（§5.4，默认且封顶 7200s）。不做定时轮换，仅在成功重连后随 epoch 递增自然刷新。</li>
 * </ul>
 * holder X 用<b>共享部署密钥</b>本地验签快速拒绝非法令牌（{@link #verify}）；“单一有效控制连接”的绑定与 epoch 权威在 owner Z，
 * 故本类只做密码学验签＋类型／协议版本／过期守卫，<b>不裁决 epoch 归属</b>（那是 owner 的职责，见 L4 binder）。
 *
 * @author mr.g
 */
public final class WsControlToken {

    /** 控制协议版本，与 {@code control_protocol.py} 的 {@code PROTOCOL_VERSION} 一致。 */
    public static final int PROTOCOL_VERSION = 1;
    public static final String TYPE_BOOTSTRAP = "bootstrap";
    public static final String TYPE_RECONNECT = "reconnect";
    /** bootstrap 默认 TTL（秒）；一次性连接引导，短时即失效。 */
    public static final long DEFAULT_BOOTSTRAP_TTL_SECONDS = 60L;
    /** reconnect TTL 上限（秒）＝Asterisk 绝对时长上限（§5.4）；超过即拒绝签发，防止误配长效令牌。 */
    public static final long MAX_RECONNECT_TTL_SECONDS = 7200L;

    private WsControlToken() {
    }

    /** 签发 bootstrap 令牌（owner 派发时；不含 epoch）。 */
    public static String signBootstrap(String secret, String sessionId, String owner, String bootId, long ttlSeconds) {
        Map<String, Object> claims = baseClaims(TYPE_BOOTSTRAP, sessionId, owner, bootId, ttlSeconds);
        return Hs256Jwt.sign(secret, claims);
    }

    /** 签发 reconnect 令牌（hello／resync 下发；含 epoch，TTL 封顶 {@link #MAX_RECONNECT_TTL_SECONDS}）。 */
    public static String signReconnect(String secret, String sessionId, String owner, String bootId,
                                       long epoch, long ttlSeconds) {
        if (ttlSeconds > MAX_RECONNECT_TTL_SECONDS) {
            throw new IllegalArgumentException("reconnect 令牌 TTL 不得超过 " + MAX_RECONNECT_TTL_SECONDS + "s，当前=" + ttlSeconds);
        }
        Map<String, Object> claims = baseClaims(TYPE_RECONNECT, sessionId, owner, bootId, ttlSeconds);
        claims.put("epoch", epoch);
        return Hs256Jwt.sign(secret, claims);
    }

    /**
     * 验签并解出 claims：委托 {@link Hs256Jwt#verify} 校验签名／过期，再守卫类型与协议版本。
     * holder 据此拿到 sessionId／owner／bootId（／epoch）去订阅中继并上报 {@code ws.bound}，最终归属由 owner 裁决。
     *
     * @throws Hs256Jwt.JwtException 签名不符／过期／格式非法／类型未知／协议版本不兼容
     */
    public static Claims verify(String secret, String jwt) {
        Map<String, Object> raw = Hs256Jwt.verify(jwt, secret);
        String type = asString(raw.get("type"));
        if (!TYPE_BOOTSTRAP.equals(type) && !TYPE_RECONNECT.equals(type)) {
            throw new Hs256Jwt.JwtException("jwt.bad_type");
        }
        long protocolVersion = asLong(raw.get("protocolVersion"), -1L);
        if (protocolVersion != PROTOCOL_VERSION) {
            throw new Hs256Jwt.JwtException("jwt.bad_protocol");
        }
        String sessionId = asString(raw.get("sessionId"));
        String owner = asString(raw.get("owner"));
        String bootId = asString(raw.get("bootId"));
        if (Fc.isBlank(sessionId) || Fc.isBlank(owner) || Fc.isBlank(bootId)) {
            throw new Hs256Jwt.JwtException("jwt.incomplete_claims");
        }
        long epoch = asLong(raw.get("epoch"), 0L);
        long exp = asLong(raw.get("exp"), 0L);
        return new Claims(type, (int) protocolVersion, sessionId, owner, bootId, epoch, exp);
    }

    private static Map<String, Object> baseClaims(String type, String sessionId, String owner, String bootId, long ttlSeconds) {
        if (Fc.isBlank(sessionId) || Fc.isBlank(owner) || Fc.isBlank(bootId)) {
            throw new IllegalArgumentException("令牌 claims sessionId／owner／bootId 均不得为空");
        }
        if (ttlSeconds <= 0) {
            throw new IllegalArgumentException("令牌 TTL 必须为正");
        }
        long nowSec = System.currentTimeMillis() / 1000L;
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("type", type);
        claims.put("protocolVersion", PROTOCOL_VERSION);
        claims.put("sessionId", sessionId);
        claims.put("owner", owner);
        claims.put("bootId", bootId);
        claims.put("iat", nowSec);
        claims.put("exp", nowSec + ttlSeconds);
        return claims;
    }

    private static String asString(Object v) {
        return (v instanceof String s) ? s : null;
    }

    private static long asLong(Object v, long def) {
        return (v instanceof Number n) ? n.longValue() : def;
    }

    /**
     * 验签通过的令牌 claims。{@code epoch} 仅 reconnect 有意义（bootstrap 恒 0）；归属／epoch 权威裁决在 owner，
     * 本记录只是密码学验签后的不可变快照。
     */
    public record Claims(String type, int protocolVersion, String sessionId, String owner, String bootId,
                         long epoch, long exp) {
        public boolean isBootstrap() {
            return TYPE_BOOTSTRAP.equals(type);
        }

        public boolean isReconnect() {
            return TYPE_RECONNECT.equals(type);
        }
    }
}
