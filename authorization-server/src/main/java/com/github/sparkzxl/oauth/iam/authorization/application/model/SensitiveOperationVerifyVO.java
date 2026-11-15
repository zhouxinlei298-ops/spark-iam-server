package com.github.sparkzxl.oauth.iam.authorization.application.model;

import java.time.Instant;
import lombok.Data;

/**
 * 敏感操作步进验证结果。
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
@Data
public class SensitiveOperationVerifyVO {

    /**
     * 是否验证通过。
     */
    private boolean verified;

    /**
     * 达成的 ACR URN。
     */
    private String achievedAcr;

    /**
     * 一次性证据过期时间（此后须重新验证）。
     */
    private Instant evidenceExpiresAt;
}
