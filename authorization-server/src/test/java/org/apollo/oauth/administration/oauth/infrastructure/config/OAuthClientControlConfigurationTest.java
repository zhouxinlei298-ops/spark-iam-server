package org.apollo.oauth.administration.oauth.infrastructure.config;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;

import org.apollo.oauth.administration.shared.contract.application.ApolloClientSpecification;
import org.apollo.oauth.administration.shared.contract.application.RegisteredClientSnapshot;
import org.apollo.oauth.sharedkernel.application.ApplicationId;
import org.apollo.oauth.sharedkernel.deployment.DeploymentContract;
import org.apollo.oauth.sharedkernel.identity.TenantId;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * <p>客户端准入规格装配测试。</p>
 * <p>受控 HTTP 回调放行只在部署 browser-origin 为 http 时传入；browser-origin 为 https 时，
 * https 回调天然全部放行，且不得为同主机的 http 回调开口。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-26
 */
class OAuthClientControlConfigurationTest {

    private final OAuthClientControlConfiguration configuration = new OAuthClientControlConfiguration();

    @Test
    void httpsBrowserOriginAssemblyKeepsHttpsRedirectsAllowedWithoutHttpAllowance() {
        ApolloClientSpecification specification = configuration.apolloClientSpecification(contract(
                "https://iam.example.com", "https://iam.example.com/api"));

        assertNull(specification.rejectionReason(server(
                "https://iam.example.com/api/bff/callback")).orElse(null));
        assertNotNull(specification.rejectionReason(server(
                "http://iam.example.com/api/bff/callback")).orElse(null));
    }

    @Test
    void httpBrowserOriginAssemblyAllowsExactDeploymentHttpRedirectUri() {
        ApolloClientSpecification specification = configuration.apolloClientSpecification(contract(
                "http://spark-user-web.apollo-test.svc.cluster.local",
                "http://spark-user-web.apollo-test.svc.cluster.local/api"));

        assertNull(specification.rejectionReason(server(
                "http://spark-user-web.apollo-test.svc.cluster.local/api/bff/callback")).orElse(null));
    }

    private static DeploymentContract contract(String browserOrigin, String issuer) {
        return new DeploymentContract(browserOrigin, "http://127.0.0.1:8701", issuer);
    }

    private static RegisteredClientSnapshot server(String redirectUri) {
        return RegisteredClientSnapshot.builder()
                .applicationId(ApplicationId.of("server-client"))
                .tenantId(TenantId.of("tenant-a"))
                .registrationId("1")
                .applicationName("Server")
                .applicationType("server")
                .clientUri("https://client.example.com")
                .applicationEnabled(true)
                .clientEnabled(true)
                .clientCredentialConfigured(true)
                .clientCredentialVerifier("{sha256}verifier")
                .clientCredentialVerifiers(Collections.singleton("{sha256}verifier"))
                .grantTypes(Collections.singleton("authorization_code"))
                .responseTypes(Collections.singleton("code"))
                .redirectUris(Collections.singleton(redirectUri))
                .scopes(new LinkedHashSet<>(Arrays.asList("openid")))
                .pkceRequired(false)
                .authorizationCodeTtlSeconds(300L)
                .accessTokenTtlSeconds(3600L)
                .refreshTokenTtlSeconds(86400L)
                .idTokenTtlSeconds(3600L)
                .build();
    }
}
