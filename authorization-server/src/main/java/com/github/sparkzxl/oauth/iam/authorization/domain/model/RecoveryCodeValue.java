package com.github.sparkzxl.oauth.iam.authorization.domain.model;

import java.util.Locale;

/**
 * <p>
 * 用户输入的恢复码值对象。
 * </p>
 * <p>
 * 领域规则：恢复码比较忽略大小写与首尾空白，字符集与分组固定为三段五位 Base32（去除易混淆字符），
 * 且只允许以 {@link VerificationDigest} 形式参与持久化与比对。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
public final class RecoveryCodeValue {

    /**
     * 允许的字符集，与生成端保持一致，去除 0/O/1/I/L 等易混淆字符。
     */
    private static final String ALLOWED_CHARACTERS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final String FORMAT = "[A-HJ-NP-Z2-9]{5}-[A-HJ-NP-Z2-9]{5}-[A-HJ-NP-Z2-9]{5}";

    private final String normalized;

    private RecoveryCodeValue(String normalized) {
        this.normalized = normalized;
    }

    /**
     * 归一化并校验用户提交的恢复码。
     *
     * @param raw 用户提交的原始文本
     * @return 恢复码值对象
     * @throws IllegalArgumentException 为空、格式或字符集非法时抛出
     */
    public static RecoveryCodeValue of(String raw) {
        String normalized = raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
        if (!normalized.matches(FORMAT) || !allowedCharacters(normalized)) {
            throw new IllegalArgumentException("recovery code format is invalid");
        }
        return new RecoveryCodeValue(normalized);
    }

    /**
     * 计算该恢复码的持久化摘要。
     *
     * @return 恢复码摘要
     */
    public VerificationDigest digest() {
        return VerificationDigest.of(normalized);
    }

    /**
     * 获取归一化后的恢复码文本；只允许用于本次一次性比对，不得持久化或输出。
     *
     * @return 归一化恢复码
     */
    public String normalized() {
        return normalized;
    }

    private static boolean allowedCharacters(String normalized) {
        for (char character : normalized.replace("-", "").toCharArray()) {
            if (ALLOWED_CHARACTERS.indexOf(character) < 0) {
                return false;
            }
        }
        return true;
    }
}
