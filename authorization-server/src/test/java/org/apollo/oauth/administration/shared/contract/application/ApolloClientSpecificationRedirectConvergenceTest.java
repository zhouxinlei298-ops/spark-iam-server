package org.apollo.oauth.administration.shared.contract.application;

import java.net.URI;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import org.apollo.oauth.sharedkernel.application.ApplicationId;
import org.apollo.oauth.sharedkernel.identity.TenantId;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * <p>
 * 准入 redirect_uri 校验收敛测试
 * </p>
 * <p>
 * scheme/host 校验只在 grants 含 authorization_code 时执行；必填规则保持不变
 * （public client 仍必须有回调，含授权码的 server client 仍必须有回调）。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
class ApolloClientSpecificationRedirectConvergenceTest {

    private static final String CLUSTER_HTTP =
            "http://spark-user-web.apollo-test.svc.cluster.local/api/bff/callback";

    @Test
    void extensionGrantOnlyServerClientWithLegacyHttpRedirectUriPasses() {
        ApolloClientSpecification specification = new ApolloClientSpecification();

        String reason = specification.rejectionReason(server(
                "refresh_token extension_password extension_ca", CLUSTER_HTTP)).orElse(null);

        assertNull(reason);
    }

    @Test
    void authorizationCodeClientWithDeploymentHttpRedirectUriIsAllowed() {
        ApolloClientSpecification specification = new ApolloClientSpecification(
                URI.create("http://spark-user-web.apollo-test.svc.cluster.local"));

        assertNull(
                specification.rejectionReason(server("authorization_code", CLUSTER_HTTP)).orElse(null));
    }

    @Test
    void authorizationCodeClientWithOtherClusterHttpRedirectUriIsRejected() {
        ApolloClientSpecification specification = new ApolloClientSpecification();

        assertNotNull(specification.rejectionReason(server(
                "authorization_code",
                "http://other-user-web.apollo-test.svc.cluster.local/api/bff/callback")));
    }

    @Test
    void configuredHttpOriginMustBeAnHttpOriginWithoutPath() {
        assertThrows(IllegalArgumentException.class,
                () -> new ApolloClientSpecification(URI.create("http://spark-user-web.local/callback")));
    }

    @Test
    void callbackValidationAllowsNonPublicHttpIpTargets() {
        ApolloClientSpecification specification = new ApolloClientSpecification();

        specification.validateCallbackUris(String.join(" ",
                "http://127.0.0.1:3000/callback",
                "http://10.1.2.3/callback",
                "http://172.16.0.1/callback",
                "http://172.31.255.254/callback",
                "http://192.168.1.1/callback",
                "http://100.64.0.1/callback",
                "http://100.127.255.254/callback",
                "http://[fd00::1]:8080/callback"));
    }

    @Test
    void callbackValidationRejectsPublicHttpButKeepsHttpsDomainSupport() {
        ApolloClientSpecification specification = new ApolloClientSpecification();

        assertThrows(IllegalArgumentException.class,
                () -> specification.validateCallbackUris("http://172.32.0.1/callback"));
        assertThrows(IllegalArgumentException.class,
                () -> specification.validateCallbackUris("http://100.128.0.1/callback"));

        specification.validateCallbackUris(String.join(" ",
                "https://172.16.0.1/callback",
                "https://100.100.100.100/callback",
                "https://api.example.com/callback"));
    }

    @Test
    void publicClientWithoutRedirectUriIsStillRejected() {
        ApolloClientSpecification specification = new ApolloClientSpecification();
        RegisteredClientSnapshot snapshot = RegisteredClientSnapshot.builder()
                .applicationId(ApplicationId.of("public-client"))
                .tenantId(TenantId.of("tenant-a"))
                .registrationId("1")
                .applicationName("Public")
                .applicationType("pc")
                .clientUri("https://client.example.com")
                .applicationEnabled(true)
                .clientEnabled(true)
                .grantTypes(values("authorization_code"))
                .responseTypes(Collections.singleton("code"))
                .scopes(values("openid"))
                .pkceRequired(true)
                .codeChallengeMethod("S256")
                .authorizationCodeTtlSeconds(300L)
                .accessTokenTtlSeconds(3600L)
                .refreshTokenTtlSeconds(86400L)
                .idTokenTtlSeconds(3600L)
                .build();

        assertNotNull(specification.rejectionReason(snapshot).orElse(null));
    }

    @Test
    void publicClientCannotSkipConsent() {
        ApolloClientSpecification specification = new ApolloClientSpecification();
        RegisteredClientSnapshot snapshot = RegisteredClientSnapshot.builder()
                .applicationId(ApplicationId.of("public-client"))
                .tenantId(TenantId.of("tenant-a"))
                .registrationId("1")
                .applicationName("Public")
                .applicationType("pc")
                .clientUri("https://client.example.com")
                .applicationEnabled(true)
                .clientEnabled(true)
                .redirectUris(Collections.singleton("https://client.example.com/callback"))
                .grantTypes(values("authorization_code"))
                .responseTypes(Collections.singleton("code"))
                .scopes(values("openid"))
                .pkceRequired(true)
                .codeChallengeMethod("S256")
                .authorizationCodeTtlSeconds(300L)
                .accessTokenTtlSeconds(3600L)
                .refreshTokenTtlSeconds(86400L)
                .idTokenTtlSeconds(3600L)
                .autoApprove(true)
                .build();

        assertEquals("public client must not skip consent",
                specification.rejectionReason(snapshot).orElse(null));
    }

    @Test
    void serverClientMayDeclareClientLevelTrust() {
        ApolloClientSpecification specification = new ApolloClientSpecification();

        assertNull(specification.rejectionReason(server("refresh_token extension_password", CLUSTER_HTTP)
                .toBuilder()
                .autoApprove(true)
                .build()).orElse(null));
    }

    @Test
    void authorizationCodeServerClientWithoutRedirectUriIsStillRejected() {
        ApolloClientSpecification specification = new ApolloClientSpecification();
        RegisteredClientSnapshot snapshot = RegisteredClientSnapshot.builder()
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
                .grantTypes(values("authorization_code"))
                .responseTypes(Collections.singleton("code"))
                .scopes(values("openid"))
                .pkceRequired(false)
                .authorizationCodeTtlSeconds(300L)
                .accessTokenTtlSeconds(3600L)
                .refreshTokenTtlSeconds(86400L)
                .idTokenTtlSeconds(3600L)
                .build();

        assertEquals("authorization_code clients must register a redirect URI",
                specification.rejectionReason(snapshot).orElse(null));
    }

    private static RegisteredClientSnapshot server(String grants, String redirectUri) {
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
                .grantTypes(values(grants))
                .responseTypes(grants.contains("authorization_code")
                        ? Collections.singleton("code") : Collections.<String>emptySet())
                .redirectUris(Collections.singleton(redirectUri))
                .scopes(values("openid"))
                .pkceRequired(false)
                .authorizationCodeTtlSeconds(300L)
                .accessTokenTtlSeconds(3600L)
                .refreshTokenTtlSeconds(86400L)
                .idTokenTtlSeconds(3600L)
                .build();
    }

    private static java.util.Set<String> values(String value) {
        return new LinkedHashSet<>(Arrays.asList(value.split("[\\s,]+")));
    }
}
