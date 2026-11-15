package com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository;

import java.util.Collections;
import com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredClientSnapshot;
import com.github.sparkzxl.oauth.sharedkernel.application.ApplicationId;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 客户端租户适配器测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class ClientTenantAdapterTest {

    @Test
    void materializesApolloOwnershipAsAnImmutableSecuritySnapshot() {
        RegisteredClientSnapshot snapshot = RegisteredClientSnapshot.builder()
                .applicationId(ApplicationId.of("console"))
                .tenantId(TenantId.of("tenant-a"))
                .registrationId("1")
                .applicationName("Console")
                .applicationType("server")
                .applicationEnabled(true)
                .clientEnabled(true)
                .clientCredentialConfigured(true)
                .clientCredentialVerifier("{sha256}active")
                .clientCredentialVerifiers(Collections.singleton("{sha256}active"))
                .grantTypes(Collections.singleton("authorization_code"))
                .responseTypes(Collections.singleton("code"))
                .redirectUris(Collections.singleton("https://console.example.com/callback"))
                .scopes(Collections.singleton("openid"))
                .pkceRequired(false)
                .authorizationCodeTtlSeconds(300L)
                .accessTokenTtlSeconds(3600L)
                .refreshTokenTtlSeconds(86400L)
                .idTokenTtlSeconds(3600L)
                .build();

        ClientTenantAdapter.ClientTenantContext tenantId =
                new ClientTenantAdapter().toTenantContext(snapshot);

        assertEquals("tenant-a", tenantId.tenantId());
        assertEquals("console", tenantId.applicationId());
        assertEquals("tenant-a", tenantId.attributes().get("tenant_id"));
        assertEquals(2, tenantId.attributes().size());
        assertEquals("console", tenantId.attributes().get("app_id"));
        assertThrows(UnsupportedOperationException.class,
                () -> tenantId.attributes().put("tenant_id", "tenant-b"));
    }
}
