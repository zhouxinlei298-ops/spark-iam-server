package com.github.sparkzxl.oauth.iam.authorization.domain.model;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Objects;

/**
 * <p>
 * 附加验证一次性材料的单向摘要（SHA-256 十六进制）。
 * </p>
 * <p>
 * 领域层只允许持有摘要：短信验证码、恢复码、投递目标等一次性材料在持久化、日志与审计中
 * 都必须以该值对象的形式出现，禁止保留明文。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
public final class VerificationDigest {

    private static final int HEX_LENGTH = 64;

    private final String value;

    private VerificationDigest(String value) {
        this.value = value;
    }

    /**
     * 计算明文材料的 SHA-256 摘要。
     *
     * @param plaintext 一次性材料明文
     * @return 摘要值对象
     * @throws IllegalArgumentException 明文为空时抛出
     * @throws IllegalStateException    运行环境缺少 SHA-256 时抛出
     */
    public static VerificationDigest of(String plaintext) {
        if (plaintext == null || plaintext.trim().isEmpty()) {
            throw new IllegalArgumentException("verification material must not be blank");
        }
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(plaintext.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(HEX_LENGTH);
            for (byte item : hash) {
                String part = Integer.toHexString(0xff & item);
                if (part.length() == 1) {
                    hex.append('0');
                }
                hex.append(part);
            }
            return new VerificationDigest(hex.toString());
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    /**
     * 由已持久化的十六进制摘要还原值对象。
     *
     * @param value 64 位十六进制摘要
     * @return 摘要值对象
     * @throws IllegalArgumentException 摘要格式非法时抛出
     */
    public static VerificationDigest ofHex(String value) {
        if (value == null || !value.matches("[0-9a-f]{" + HEX_LENGTH + "}")) {
            throw new IllegalArgumentException("verification digest must be 64 lowercase hexadecimal characters");
        }
        return new VerificationDigest(value);
    }

    /**
     * 获取十六进制摘要。
     *
     * @return 64 位十六进制摘要
     */
    public String value() {
        return value;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof VerificationDigest)) {
            return false;
        }
        return value.equals(((VerificationDigest) other).value);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int hashCode() {
        return Objects.hash(value);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        return "VerificationDigest{" + value + '}';
    }
}
