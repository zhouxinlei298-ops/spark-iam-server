package com.github.sparkzxl.security.keyring.api;

/**
 * 稳定密钥用途及其唯一允许的第一阶段算法；业务不得临时选择其他算法。
 *
 * @author zhouxinlei
 * @see SecurityKeyAlgorithm
 * @since 2026-10-07
 */
public enum SecurityKeyPurpose {
    /**
     * verification 凭据与待确认的 TOTP enrollment。
     */
    VERIFICATION_SECRET_ENCRYPTION(SecurityKeyAlgorithm.AES_256_GCM),
    /**
     * BFF 与管理面同批发布的租户上下文签名。
     */
    BFF_TENANT_CONTEXT_SIGNING(SecurityKeyAlgorithm.HMAC_SHA_256),
    /**
     * 安全审计的不可逆主体/租户引用。
     */
    AUDIT_REFERENCE_HMAC(SecurityKeyAlgorithm.HMAC_SHA_256),
    /**
     * 上游 social subject 的版本化查询摘要。
     */
    SOCIAL_SUBJECT_HMAC(SecurityKeyAlgorithm.HMAC_SHA_256),
    /**
     * social subject 与 provider secret document 的隔离加密。
     */
    SOCIAL_SECRET_STORE_ENCRYPTION(SecurityKeyAlgorithm.AES_256_GCM),
    /**
     * 租户 SMTP 密码保护。
     */
    TENANT_EMAIL_PASSWORD_ENCRYPTION(SecurityKeyAlgorithm.AES_256_GCM),
    /**
     * OSS credential sealing 基础设施边界，消费方迁移另行完成。
     */
    OSS_CREDENTIAL_SEALING(SecurityKeyAlgorithm.AES_256_GCM);

    /**
     * 当前用途唯一允许的算法，材料固定为 32 bytes。
     */
    private final SecurityKeyAlgorithm algorithm;

    /**
     * 绑定稳定用途与固定算法。
     *
     * @param algorithm 用途允许的算法
     */
    SecurityKeyPurpose(SecurityKeyAlgorithm algorithm) {
        this.algorithm = algorithm;
    }

    /**
     * 返回用途允许的算法。
     *
     * @return 用途允许的算法
     */
    public SecurityKeyAlgorithm algorithm() {
        return algorithm;
    }
}
