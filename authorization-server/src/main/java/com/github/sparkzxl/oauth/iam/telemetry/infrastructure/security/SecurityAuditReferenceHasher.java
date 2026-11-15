package com.github.sparkzxl.oauth.iam.telemetry.infrastructure.security;

import com.github.sparkzxl.security.keyring.api.AuditReferenceHasher;

/**
 * 安全审计ReferenceHasher。
 *
 * @author zhouxinlei
 * @see com.github.sparkzxl.security.keyring.infrastructure.runtime.SecurityKeyringConfiguration
 * @since 2026-10-07
 */
public final class SecurityAuditReferenceHasher {
    public static final SecurityAuditReferenceHasher NO_OP = new SecurityAuditReferenceHasher(null);
    private final AuditReferenceHasher hasher;

    /**
     * 装配审计引用服务；null 仅用于审计关闭时省略可选引用。
     *
     * @param hasher AUDIT_REFERENCE_HMAC 用途服务，或 NO_OP 使用的 null
     */
    public SecurityAuditReferenceHasher(AuditReferenceHasher hasher) {
        this.hasher = hasher;
    }

    /**
     * 生成新格式不可逆引用；关闭或空输入返回 null，绝不回退原始标识。
     *
     * @param value 原始稳定标识，禁止记录
     * @return 带 keyId/version 的引用；未启用时为 null
     */
    public String reference(String value) {
        if (hasher == null || value == null || value.trim().isEmpty()) {
            return null;
        }
        return hasher.hash(value);
    }
}
