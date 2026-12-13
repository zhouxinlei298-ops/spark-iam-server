package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.relay;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * 接片票据 HMAC 签名器：密钥以代码常量写死，密钥变更即发版。
 *
 * <p>签名串为 {@code sessionId + "|" + partNumber + "|" + expires}（各参数不含分隔符，
 * sessionId 由入口 32 位十六进制校验保证）。算法 HmacSHA256，结果 Base64URL 无 padding。
 * 写死密钥存在「反编译可得 → 伪造接片 URL」的固有风险，缓解为双层防线：
 * 签名校验之外仍要求会话存在、状态为 UPLOADING 且归属当前主体，票据 62 分钟时效，
 * 消费面为管理台内部上传；接片面扩大时再评估迁移 keyring。</p>
 *
 * @author zhouxinlei
 * @since 2026-12-12
 */
public final class OssUploadRelayTicketSigner {

    /**
     * HMAC-SHA256 固定密钥（32 字节）；写死约定见类注释，变更 = 发版。
     */
    private static final byte[] SECRET_KEY = {
        (byte) 0x5a, (byte) 0x31, (byte) 0xd4, (byte) 0x8c, (byte) 0x9e, (byte) 0x6b,
        (byte) 0x21, (byte) 0xf7, (byte) 0xa0, (byte) 0x45, (byte) 0xcc, (byte) 0x18,
        (byte) 0x77, (byte) 0xe3, (byte) 0x09, (byte) 0xb2, (byte) 0x6d, (byte) 0x54,
        (byte) 0xfa, (byte) 0x8e, (byte) 0x1c, (byte) 0x93, (byte) 0x60, (byte) 0xdb,
        (byte) 0x2f, (byte) 0xc8, (byte) 0x47, (byte) 0x1a, (byte) 0xbe, (byte) 0x03,
        (byte) 0x75, (byte) 0xd6
    };

    private static final String HMAC_ALGORITHM = "HmacSHA256";

    /**
     * 分隔符；签名串严格拼接，各参数自身不得包含该字符。
     */
    private static final String SEPARATOR = "|";

    /**
     * 票据默认有效期分钟数，与上传会话租约（markInitialized 62 分钟）对齐。
     */
    private static final long TICKET_TTL_MINUTES = 62;

    private OssUploadRelayTicketSigner() {
    }

    /**
     * 生成默认过期时间戳（epoch 毫秒）。
     *
     * @return 当前时间加票据有效期
     */
    public static long defaultExpiresAt() {
        return System.currentTimeMillis() + TICKET_TTL_MINUTES * 60 * 1000L;
    }

    /**
     * 计算接片票据签名。
     *
     * @param sessionId 服务端上传会话标识（32 位十六进制）
     * @param partNumber 分片编号，从 1 开始
     * @param expiresAt 过期时间戳（epoch 毫秒）
     * @return Base64URL 无 padding 签名
     */
    public static String sign(String sessionId, int partNumber, long expiresAt) {
        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(hmacPayload(sessionId, partNumber, expiresAt));
    }

    /**
     * 校验接片票据签名与时效。
     *
     * @param sessionId 服务端上传会话标识
     * @param partNumber 分片编号，从 1 开始
     * @param expiresAt 过期时间戳（epoch 毫秒）
     * @param signature 待校验签名
     * @return 签名匹配且未过期返回 true
     */
    public static boolean verify(
            String sessionId, int partNumber, long expiresAt, String signature) {
        if (signature == null || signature.isEmpty()) {
            return false;
        }
        if (expiresAt <= 0 || expiresAt <= System.currentTimeMillis()) {
            return false;
        }
        byte[] actual;
        try {
            actual = Base64.getUrlDecoder().decode(signature);
        } catch (IllegalArgumentException invalidEncoding) {
            return false;
        }
        byte[] expected = hmacPayload(sessionId, partNumber, expiresAt);
        return MessageDigest.isEqual(expected, actual);
    }

    private static byte[] hmacPayload(String sessionId, int partNumber, long expiresAt) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(SECRET_KEY, HMAC_ALGORITHM));
            byte[] payload = (sessionId + SEPARATOR + partNumber + SEPARATOR + expiresAt)
                    .getBytes(StandardCharsets.UTF_8);
            return mac.doFinal(payload);
        } catch (Exception e) {
            throw new IllegalStateException("接片票据签名失败", e);
        }
    }
}
