package com.qidiangk.smart.voice.realtime.routing;

import top.jpower.core.util.utils.Fc;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Map;

/**
 * 内部命令 HMAC-SHA256 服务签名（方案 §5.3 L346）。签名覆盖 {@code commandId／op／请求体摘要／expiry} 四项，
 * 请求体摘要（SHA-256）再覆盖全部归属字段与 args，从而任何字段被篡改都会使签名失效。校验同时拒绝<b>已过期</b>命令
 * （防重放），并以<b>定长时间比较</b>比对签名（防时序侧信道）。
 * <p>
 * 纯 JDK（{@code javax.crypto.Mac}＋{@code MessageDigest}）实现，不复用三方 {@code SignUtils}（其为 private 且属无关业务），
 * 无新增依赖。纯逻辑、无框架依赖，可直接单测。
 *
 * @author mr.g
 */
public final class RealtimeCommandSignature {

    private static final String HMAC_ALG = "HmacSHA256";

    private RealtimeCommandSignature() {
    }

    /** 对命令签名（就地填充并返回 signature）。 */
    public static String sign(String secret, RealtimeCommand cmd) {
        String sig = sign(secret, cmd.getCommandId(), cmd.getOp(), bodyDigest(cmd), cmd.getExpiry());
        cmd.setSignature(sig);
        return sig;
    }

    /** HMAC-SHA256(secret, commandId\nop\nbodyDigest\nexpiry) 的十六进制签名。 */
    public static String sign(String secret, String commandId, String op, String bodyDigest, long expiry) {
        StringBuilder canonical = new StringBuilder();
        append(canonical, commandId); append(canonical, op); append(canonical, bodyDigest);
        append(canonical, Long.toString(expiry));
        return hmacSha256Hex(canonical.toString(), secret);
    }

    /** 请求体摘要：SHA-256(canonicalBody) 十六进制。 */
    public static String bodyDigest(RealtimeCommand cmd) {
        return sha256Hex(canonicalBody(cmd));
    }

    /**
     * 校验命令签名：过期即拒；重算签名并定长时间比较。
     *
     * @return {@code true} 签名有效且未过期
     */
    public static boolean verify(String secret, RealtimeCommand cmd) {
        if (cmd == null || Fc.isBlank(cmd.getSignature())) {
            return false;
        }
        if (cmd.getExpiry() <= System.currentTimeMillis()) {
            return false; // 短时有效期已过（防重放，§5.3 L346）
        }
        return constantTimeEquals(sign(secret, cmd.getCommandId(), cmd.getOp(), bodyDigest(cmd), cmd.getExpiry()),
                cmd.getSignature());
    }

    /** 字段固定顺序、参数按键排序、长度前缀消除分隔符碰撞。 */
    static String canonicalBody(RealtimeCommand c) {
        StringBuilder out = new StringBuilder();
        append(out, Integer.toString(c.getVersion())); append(out, c.getCluster());
        append(out, c.getCommandId()); append(out, c.getOp());
        append(out, c.getTenant()); append(out, c.getSessionId());
        append(out, c.getChannelUniqueId()); append(out, c.getChannelName());
        append(out, c.getOwner()); append(out, c.getBootId());
        append(out, Long.toString(c.getExpiry()));
        Map<String, String> args = c.getArgs() == null ? Map.of() : c.getArgs();
        new java.util.TreeMap<>(args).forEach((k, v) -> { append(out, k); append(out, v); });
        return out.toString();
    }

    private static void append(StringBuilder out, String value) {
        if (value == null) { out.append("-1:"); }
        else { out.append(value.length()).append(':').append(value); }
    }

    private static String hmacSha256Hex(String data, String secret) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALG);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_ALG));
            return toHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 计算失败", e);
        }
    }

    private static String sha256Hex(String data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return toHex(md.digest(data.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 不可用", e);
        }
    }

    /** 定长时间比较，避免按字符短路的时序侧信道。 */
    private static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null) {
            return false;
        }
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }

    private static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString();
    }
}
