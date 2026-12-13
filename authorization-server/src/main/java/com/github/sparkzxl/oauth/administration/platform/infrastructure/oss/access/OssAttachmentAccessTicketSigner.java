package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.access;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * 附件短期访问票据签名器：密钥以代码常量写死，密钥变更即发版。
 *
 * <p>签名串为 {@code attachmentId + "|" + expires}（均为数字，不含分隔符）。
 * 算法 HmacSHA256，结果 Base64URL 无 padding。访问端点对携带票据的请求做
 * 常量时间校验与时效校验，过期或篡改返回 403；不带票据的请求继续走
 * 登录态与归属鉴权（显式下载/历史地址兼容）。</p>
 *
 * @author zhouxinlei
 * @since 2026-12-12
 */
public final class OssAttachmentAccessTicketSigner {

    /**
     * HMAC-SHA256 固定密钥（32 字节）；与接片票据密钥相互独立。
     */
    private static final byte[] SECRET_KEY = {
        (byte) 0xc2, (byte) 0x7f, (byte) 0x18, (byte) 0xa9, (byte) 0x3d, (byte) 0x64,
        (byte) 0x8b, (byte) 0xf1, (byte) 0x05, (byte) 0xd7, (byte) 0x2e, (byte) 0x9c,
        (byte) 0x4a, (byte) 0xb8, (byte) 0x61, (byte) 0xe3, (byte) 0x97, (byte) 0x0f,
        (byte) 0x35, (byte) 0xca, (byte) 0x78, (byte) 0x1d, (byte) 0xbe, (byte) 0x52,
        (byte) 0x8f, (byte) 0x26, (byte) 0xd1, (byte) 0x6b, (byte) 0xa4, (byte) 0x0e,
        (byte) 0x7c, (byte) 0x93
    };

    private static final String HMAC_ALGORITHM = "HmacSHA256";

    /**
     * 分隔符；签名串严格拼接。
     */
    private static final String SEPARATOR = "|";

    /**
     * 票据默认有效期秒数，与原短期直链（getObjectUrl）有效期口径一致。
     */
    private static final long TICKET_TTL_SECONDS = 300L;

    private OssAttachmentAccessTicketSigner() {
    }

    /**
     * 生成默认过期时间戳（epoch 毫秒）。
     *
     * @return 当前时间加票据有效期
     */
    public static long defaultExpiresAt() {
        return System.currentTimeMillis() + TICKET_TTL_SECONDS * 1000L;
    }

    /**
     * 计算附件访问票据签名。
     *
     * @param attachmentId 附件主键
     * @param expiresAt 过期时间戳（epoch 毫秒）
     * @return Base64URL 无 padding 签名
     */
    public static String sign(long attachmentId, long expiresAt) {
        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(hmacPayload(attachmentId, expiresAt));
    }

    /**
     * 校验附件访问票据签名与时效。
     *
     * @param attachmentId 附件主键
     * @param expiresAt 过期时间戳（epoch 毫秒）
     * @param signature 待校验签名
     * @return 签名匹配且未过期返回 true
     */
    public static boolean verify(long attachmentId, long expiresAt, String signature) {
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
        return MessageDigest.isEqual(hmacPayload(attachmentId, expiresAt), actual);
    }

    private static byte[] hmacPayload(long attachmentId, long expiresAt) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(SECRET_KEY, HMAC_ALGORITHM));
            byte[] payload =
                    (attachmentId + SEPARATOR + expiresAt).getBytes(StandardCharsets.UTF_8);
            return mac.doFinal(payload);
        } catch (Exception e) {
            throw new IllegalStateException("附件访问票据签名失败", e);
        }
    }
}
