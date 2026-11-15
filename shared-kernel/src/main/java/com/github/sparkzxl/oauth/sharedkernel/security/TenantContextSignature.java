package com.github.sparkzxl.oauth.sharedkernel.security;

/**
 * 租户上下文Signature。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
public final class TenantContextSignature {

    public static final String TIMESTAMP_HEADER = "X-Apollo-Bff-Tenant-Timestamp";
    public static final String SIGNATURE_HEADER = "X-Apollo-Bff-Tenant-Signature";
    public static final String SOURCE_HEADER = "X-Apollo-Bff-Source";
    public static final String APOLLO_USER_WEB_ADMIN_SOURCE = "spark-user-web-admin";

    private TenantContextSignature() {
    }
}
