package com.qidiangk.smart.voice.realtime.remoteagent;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import top.jpower.core.util.utils.Fc;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 纯 JDK HS256 JWT 原语（方案 §6.1 L372／§6.3 L401-402）：签发与校验以 HMAC-SHA256 保护的 JSON Web Token。
 * <p>
 * customize 的两类短时令牌——LiveKit 服务端 API 访问令牌（{@code livekit.LiveKitAccessToken}）与 WS 控制通道
 * bootstrap／reconnect 令牌（{@link WsControlToken}）——共用本原语。项目未在 smart-aicc 引入 {@code io.jsonwebtoken}
 * （仅 smart-auth／gateway 使用，非本模块依赖），故按已确立的 {@link com.qidiangk.smart.voice.realtime.routing.RealtimeCommandSignature}
 * 纯 JDK HMAC 模式实现，<b>不新增依赖</b>。
 * <p>
 * 校验按 JWT 规范在<b>收到的原始</b> {@code header.payload} 段上重算 HMAC 并做<b>定长时间比较</b>（不依赖 JSON 键序、
 * 防时序侧信道），签名不符、格式非法或 {@code exp} 已过期一律拒绝。本原语只负责签名与过期，不解释业务 claims
 * （type／owner／epoch 等语义校验由调用方承担）。
 *
 * @author mr.g
 */
public final class Hs256Jwt {

    /** JWT 固定头部：{@code {"alg":"HS256","typ":"JWT"}}（本项目只签发 HS256，不接受 alg 协商）。 */
    private static final String HEADER_JSON = "{\"alg\":\"HS256\",\"typ\":\"JWT\"}";
    private static final String HMAC_ALG = "HmacSHA256";
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<Map<String, Object>> CLAIMS_TYPE = new TypeReference<>() {
    };

    private Hs256Jwt() {
    }

    /**
     * 签发 HS256 JWT。claims 由调用方构造（应含 {@code exp} 秒级过期）；本方法不追加任何字段，
     * 序列化后的 payload 段即被签名的确切字节。
     *
     * @param secret HMAC 密钥（部署级服务签名密钥／LiveKit API secret），不得为空
     * @param claims 声明集合（有序，值限 JSON 标量／嵌套）
     * @return 紧凑序列化 JWT：{@code base64url(header).base64url(payload).base64url(sig)}
     */
    public static String sign(String secret, Map<String, Object> claims) {
        if (Fc.isBlank(secret)) {
            throw new IllegalArgumentException("JWT 签名密钥不能为空");
        }
        if (claims == null) {
            throw new IllegalArgumentException("JWT claims 不能为空");
        }
        try {
            String headerSeg = base64Url(HEADER_JSON.getBytes(StandardCharsets.UTF_8));
            String payloadSeg = base64Url(MAPPER.writeValueAsBytes(new LinkedHashMap<>(claims)));
            String signingInput = headerSeg + "." + payloadSeg;
            String sigSeg = base64Url(hmacSha256(signingInput, secret));
            return signingInput + "." + sigSeg;
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HS256 签名失败", e);
        } catch (Exception e) {
            throw new IllegalStateException("JWT payload 序列化失败", e);
        }
    }

    /**
     * 校验并解出 claims：重算签名定长时间比较，拒绝格式非法／签名不符／已过期（{@code exp}）。
     *
     * @return 解析后的 claims（含 {@code exp} 等）
     * @throws JwtException 校验失败（消息只给错误类别，绝不回显令牌或密钥）
     */
    public static Map<String, Object> verify(String jwt, String secret) {
        if (Fc.isBlank(secret)) {
            throw new JwtException("jwt.missing_secret");
        }
        if (Fc.isBlank(jwt)) {
            throw new JwtException("jwt.malformed");
        }
        String[] parts = jwt.split("\\.");
        if (parts.length != 3) {
            throw new JwtException("jwt.malformed");
        }
        String signingInput = parts[0] + "." + parts[1];
        byte[] expectedSig;
        byte[] actualSig;
        try {
            expectedSig = hmacSha256(signingInput, secret);
            actualSig = Base64.getUrlDecoder().decode(parts[2]);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new JwtException("jwt.malformed");
        }
        if (!MessageDigest.isEqual(expectedSig, actualSig)) {
            throw new JwtException("jwt.bad_signature");
        }
        Map<String, Object> claims;
        try {
            claims = MAPPER.readValue(Base64.getUrlDecoder().decode(parts[1]), CLAIMS_TYPE);
        } catch (Exception e) {
            throw new JwtException("jwt.bad_payload");
        }
        Object exp = claims.get("exp");
        if (exp instanceof Number n && n.longValue() * 1000L < System.currentTimeMillis()) {
            throw new JwtException("jwt.expired");
        }
        return claims;
    }

    private static byte[] hmacSha256(String data, String secret) throws GeneralSecurityException {
        Mac mac = Mac.getInstance(HMAC_ALG);
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_ALG));
        return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
    }

    private static String base64Url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** JWT 校验失败；{@link #getMessage()} 仅为错误类别码，不含令牌／密钥／claims 内容。 */
    public static class JwtException extends RuntimeException {
        public JwtException(String code) {
            super(code);
        }
    }
}
