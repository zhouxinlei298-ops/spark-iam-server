package com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository;

import com.github.sparkzxl.iam.server.token.ClientTokenPolicyOverride;
import java.time.Duration;
import java.util.Collections;
import com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredClientSnapshot;
import com.github.sparkzxl.oauth.sharedkernel.application.ApplicationId;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Apollo令牌策略适配器测试。
 *
 * @author zhouxinlei
 * @since 2026-09-05
 */
class ApolloTokenPolicyAdapterTest {

    @Test
    void convertsEveryApolloTtlIntoASparkIamOverrideBoundToTheApplicationId() {
        RegisteredClientSnapshot snapshot = snapshot(301L, 3601L, 86401L, 1801L);

        ClientTokenPolicyOverride override = new ApolloTokenPolicyAdapter().toOverride(snapshot);

        assertEquals("policy-client", override.policyId());
        assertEquals(Duration.ofSeconds(301L), override.authorizationCodeTtl());
        assertEquals(Duration.ofSeconds(3601L), override.accessTokenTtl());
        assertEquals(Duration.ofSeconds(86401L), override.refreshTokenTtl());
        assertEquals(Duration.ofSeconds(1801L), override.idTokenTtl());
        assertFalse(override.isEmpty());
    }

    @Test
    void absentApolloTtlsRemainEmptySoSparkIamCanApplyItsEffectivePolicy() {
        RegisteredClientSnapshot snapshot = snapshot(null, null, null, null);

        ClientTokenPolicyOverride override = new ApolloTokenPolicyAdapter().toOverride(snapshot);

        assertEquals("policy-client", override.policyId());
        assertNull(override.authorizationCodeTtl());
        assertNull(override.accessTokenTtl());
        assertNull(override.refreshTokenTtl());
        assertNull(override.idTokenTtl());
        assertTrue(override.isEmpty());
    }

    private RegisteredClientSnapshot snapshot(Long authorizationCodeTtl, Long accessTokenTtl,
                                              Long refreshTokenTtl, Long idTokenTtl) {
        return RegisteredClientSnapshot.builder()
                .applicationId(ApplicationId.of("policy-client"))
                .tenantId(TenantId.of("tenant-a"))
                .registrationId("1")
                .applicationName("Policy Client")
                .applicationType("server")
                .clientUri("https://client.example.com")
                .applicationEnabled(true)
                .clientEnabled(true)
                .clientCredentialConfigured(true)
                .clientCredentialVerifier("{sha256}active")
                .clientCredentialVerifiers(Collections.singleton("{sha256}active"))
                .grantTypes(Collections.singleton("authorization_code"))
                .responseTypes(Collections.singleton("code"))
                .redirectUris(Collections.singleton("https://client.example.com/callback"))
                .scopes(Collections.singleton("openid"))
                .pkceRequired(false)
                .authorizationCodeTtlSeconds(authorizationCodeTtl)
                .accessTokenTtlSeconds(accessTokenTtl)
                .refreshTokenTtlSeconds(refreshTokenTtl)
                .idTokenTtlSeconds(idTokenTtl)
                .tokenEndpointAuthenticationMethod("client_secret_post")
                .build();
    }
}
