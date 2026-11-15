package com.github.sparkzxl.oauth.sharedkernel.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 租户上下文Signature测试。
 *
 * @author zhouxinlei
 * @since 2026-09-14
 */
class TenantContextSignatureTest {
    @Test
    void keepsWireHeaderNamesStable() {
        assertEquals("X-Apollo-Bff-Source", TenantContextSignature.SOURCE_HEADER);
        assertEquals("X-Apollo-Bff-Tenant-Timestamp", TenantContextSignature.TIMESTAMP_HEADER);
        assertEquals("X-Apollo-Bff-Tenant-Signature", TenantContextSignature.SIGNATURE_HEADER);
        assertEquals("spark-user-web-admin", TenantContextSignature.APOLLO_USER_WEB_ADMIN_SOURCE);
    }
}
