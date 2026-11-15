package com.github.sparkzxl.oauth.administration.shared.contract.identity;

/**
 * <p>
 * CA 证书身份不存在或不可用。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-07
 */
public class CaIdentityNotFoundException extends RuntimeException {

    /**
     * CA 身份不可用原因。
     *
     * @author zhouxinlei
     * @since 2026-09-07
     */
    public enum Reason {
        CERTIFICATE_NOT_FOUND,
        CERTIFICATE_NOT_BOUND,
        BOUND_USER_NOT_FOUND,
        TENANT_MISMATCH,
        CERTIFICATE_NOT_TRUSTED
    }

    private final Reason reason;

    /**
     * CaIdentityNotFoundException构造器。
     *
     * @param reason reason参数
     */
    public CaIdentityNotFoundException(Reason reason) {
        super(reason.name());
        this.reason = reason;
    }

    /**
     * 原因。
     *
     * @return 处理结果
     */
    public Reason reason() {
        return reason;
    }
}
