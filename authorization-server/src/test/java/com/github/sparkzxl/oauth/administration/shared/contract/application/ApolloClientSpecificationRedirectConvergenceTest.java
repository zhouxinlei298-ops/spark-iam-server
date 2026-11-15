package com.github.sparkzxl.oauth.administration.shared.contract.application;

import java.net.URI;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import com.github.sparkzxl.oauth.sharedkernel.application.ApplicationId;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;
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
        ApolloClientSpecification specification = new ApolloClientSpecification();

        assertNull(
                specification.rejectionReason(server("authorization_code", CLUSTER_HTTP)).orElse(null));
    }

    @Test
    void authorizationCodeClientWithAnyAbsoluteHttpRedirectUriIsAllowed() {
        ApolloClientSpecification specification = new ApolloClientSpecification();

        // 全放开：http/https 绝对 URI 均可，授权由客户端登记（管理面受控）保证
        assertNull(specification.rejectionReason(server(
                "authorization_code",
                "http://other-user-web.apollo-test.svc.cluster.local/api/bff/callback")).orElse(null));
        assertNull(specification.rejectionReason(server(
                "authorization_code",
                "http://apollodev-zj-platform.gongbaow.com/api/platform/bff/callback")).orElse(null));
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
    void callbackValidationAllowsPublicHttpAndHttpsDomainSupport() {
        ApolloClientSpecification specification = new ApolloClientSpecification();

        // 全放开：公网 HTTP 也允许；仍拒绝非绝对 URI 与带 fragment 的值
        specification.validateCallbackUris(String.join(" ",
                "http://172.32.0.1/callback",
                "http://100.128.0.1/callback",
                "http://apollodev-zj-platform.gongbaow.com/api/platform/bff/callback",
                "https://api.example.com/callback"));
        assertThrows(IllegalArgumentException.class,
                () -> specification.validateCallbackUris("/relative/callback"));
        assertThrows(IllegalArgumentException.class,
                () -> specification.validateCallbackUris("https://api.example.com/callback#frag"));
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
