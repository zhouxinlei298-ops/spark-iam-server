package com.github.sparkzxl.oauth.administration.shared.contract.identity;

/**
 * <p>
 * 认证身份快照不存在或不可用。
 * </p>
 *
 * <p>reason 仅用于内部审计和低基数事件，不得直接作为协议响应描述。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-07
 */
public class IdentitySnapshotNotFoundException extends RuntimeException {

    /**
     * 身份快照不可用原因。
     *
     * @author zhouxinlei
     * @since 2026-09-07
     */
    public enum Reason {
        USER_NOT_FOUND,
        USER_DISABLED,
        TENANT_MISMATCH,
        INVALID_SUBJECT
    }

    private final Reason reason;

    /**
     * IdentitySnapshotNotFoundException构造器。
     *
     * @param reason reason参数
     */
    public IdentitySnapshotNotFoundException(Reason reason) {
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
