package org.apollo.security.keyring.api;

/**
 * 安全密钥异常。
 *
 * @author zhouxinlei
 * @see org.apollo.security.keyring.api.SecurityKeyPurpose
 * @since 2026-10-07
 */
public final class SecurityKeyException extends IllegalStateException {
    /**
     * 可公开的错误分类；异常不保留可能包含源值的 cause。
     *
     * @author zhouxinlei
     * @since 2026-10-07
     */
    public enum Code {
        MISSING,
        INVALID_FORMAT,
        INVALID_LENGTH,
        DISABLED,
        SOURCE_UNAVAILABLE,
        DUPLICATE,
        INVALID_CONFIGURATION,
        CRYPTO_FAILURE
    }

    private final Code code;

    /**
     * 创建不含材料、来源值或敏感 cause 的分类异常。
     *
     * @param code 不含敏感值的错误分类
     */
    public SecurityKeyException(Code code) {
        super("Security keyring: " + code.name());
        this.code = code;
    }

    /**
     * 返回不含敏感值的错误分类。
     *
     * @return 不含敏感值的错误分类
     */
    public Code code() {
        return code;
    }
}
