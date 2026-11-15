package com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository;

import com.github.sparkzxl.iam.core.oauth2.ExtensionOAuth2Grant;
import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;
import com.github.sparkzxl.iam.core.oauth2.SocialLoginTicketGrant;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.client.RegisteredClientNotFoundException;
import com.github.sparkzxl.iam.server.client.RegisteredClientRejectedException;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.config.OAuthClientControlConfiguration;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApolloClientSpecification;
import com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredClientSnapshot;
import com.github.sparkzxl.oauth.sharedkernel.application.ApplicationId;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * ApolloRegistered客户端Repository测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
class ApolloRegisteredClientRepositoryTest {

    @Mock
    private RegisteredClientSnapshotQueryPort registeredClientSnapshotQuery;

    private ApolloRegisteredClientRepository repository;

    @BeforeEach
    void setUp() {
        repository = new ApolloRegisteredClientRepository(registeredClientSnapshotQuery,
                new RegisteredClientSnapshotAssembler(new ApolloClientSpecification(),
                        new ApolloTokenPolicyAdapter(), new ClientTenantAdapter()),
                disabledPolicyService());
    }

    @Test
    void pcClientIsPublicAndRequiresS256Pkce() {
        stub("master", snapshot("master", "pc", true, false, null, "authorization_code", true, "S256", true));

        RegisteredClient client = repository.findByClientId("master");

        assertEquals("none", client.clientAuthenticationMethod());
        assertNull(client.clientSecretHash());
        assertTrue(client.requirePkce());
        assertEquals(Collections.singleton("S256"), client.codeChallengeMethods());
        assertEquals(Collections.singleton(OAuth2Grant.AUTHORIZATION_CODE), client.grantTypes());
        assertEquals("master", client.id());
        assertEquals("tenant-a", client.attributes().get("tenant_id"));
        assertEquals("master", client.attributes().get("app_id"));
        verify(registeredClientSnapshotQuery).findByApplicationId(ApplicationId.of("master"));
    }

    @Test
    void publicClientRejectsSocialLoginGrant() {
        // extension_social_login_ticket 是机密客户端扩展授权；公开客户端不得携带
        stub("portal", snapshot("portal", "pc", true, false, null, "authorization_code extension_social_login_ticket", true,
                "S256", true));

        assertRejected("portal",
                "public client must use authorization_code with PKCE S256 and without a secret");
    }

    @Test
    void unsupportedGrantRejectionCarriesTheSparkIamAdmissionReason() {
        stub("legacy-grant-client", snapshot("legacy-grant-client", "server", true, true,
                "{sha256}derived-verifier", "implicit", false, null, true));

        assertRejected("legacy-grant-client", "grant is not approved for SparkIAM");
    }

    @Test
    void serverClientUsesTheDerivedCredentialVerifierAndConfiguredGrants() {
        stub("report-service", snapshot("report-service", "server", true, true, "{sha256}derived-verifier",
                "authorization_code client_credentials", false, null, true));

        RegisteredClient client = repository.findByClientId("report-service");

        assertEquals("client_secret_post", client.clientAuthenticationMethod());
        assertEquals("{sha256}derived-verifier", client.clientSecretHash());
        assertEquals(Collections.singleton("{sha256}derived-verifier"), client.clientSecretHashes());
        assertTrue(client.grantTypes().contains(OAuth2Grant.AUTHORIZATION_CODE));
        assertTrue(client.grantTypes().contains(OAuth2Grant.CLIENT_CREDENTIALS));
    }

    @Test
    void clientConfiguredTtlsRemainPolicyOverridesUntilSparkIamResolvesTheEffectivePolicy() {
        stub("policy-client", snapshot("policy-client", "server", true, true, "{sha256}derived-verifier",
                "authorization_code", false, null, true));

        RegisteredClient client = repository.findByClientId("policy-client");

        assertEquals(java.time.Duration.ofSeconds(300), client.authorizationCodeTtl());
        assertEquals(java.time.Duration.ofSeconds(3600), client.accessTokenTtl());
        assertEquals(java.time.Duration.ofSeconds(86400), client.refreshTokenTtl());
        assertEquals(java.time.Duration.ofSeconds(3600), client.idTokenTtl());
    }

    @Test
    void nonPositiveClientTtlOverrideIsRejected() {
        RegisteredClientSnapshot snapshot = snapshot("invalid-ttl", "server", true, true,
                "{sha256}derived-verifier", "authorization_code", false, null, true);
        RegisteredClientSnapshot invalid = snapshot.toBuilder()
                .authorizationCodeTtlSeconds(0L)
                .build();
        stub("invalid-ttl", invalid);

        assertRejected("invalid-ttl", "client duration overrides must be positive");
    }

    @Test
    void serverClientPassesAllConfiguredCredentialVerifiersToSparkIam() {
        stub("resource-bound", serverSnapshotBuilder("resource-bound")
                .applicationType("server")
                .applicationEnabled(true)
                .clientEnabled(true)
                .clientCredentialConfigured(true)
                .clientCredentialVerifier("{sha256}derived-verifier")
                .clientCredentialVerifiers(values("{sha256}derived-verifier"))
                .grantTypes(values("client_credentials"))
                .responseTypes(Collections.singleton("code"))
                .redirectUris(Collections.singleton("https://client.example.com/callback"))
                .postLogoutRedirectUris(Collections.emptySet())
                .scopes(values("openid"))
                .pkceRequired(false)
                .resourceIndicator("https://api.example.com/orders")
                .resourceIndicator("https://api.example.com/refunds")
                .build());

        RegisteredClient client = repository.findByClientId("resource-bound");

        assertEquals(new LinkedHashSet<>(Arrays.asList("https://api.example.com/orders",
                        "https://api.example.com/refunds")), client.resourceIndicators(),
                "应用绑定必须进入框架 RegisteredClient，授权与签发才能按绑定集合校验 resource");
    }

    @Test
    void clientWithoutResourceBindingsGetsEmptyIndicatorSet() {
        stub("no-bindings", snapshot("no-bindings", "server", true, true, "{sha256}derived-verifier",
                "client_credentials", false, null, true));

        RegisteredClient client = repository.findByClientId("no-bindings");

        assertTrue(client.resourceIndicators().isEmpty(),
                "没有绑定时不得回落默认受众，只能是空集合（任何 resource 都会被拒绝）");
    }

    @Test
    void serverClientPassesAllConfiguredCredentialVerifiersToSparkIamFixtureBody() {
        RegisteredClientSnapshot snapshot = RegisteredClientSnapshot.builder()
                .applicationId(ApplicationId.of("multi-secret"))
                .tenantId(TenantId.of("tenant-a"))
                .registrationId("1")
                .applicationName("multi-secret name")
                .applicationType("server")
                .clientUri("https://client.example.com")
                .logoUri("https://client.example.com/logo.png")
                .description("description")
                .applicationEnabled(true)
                .clientEnabled(true)
                .clientCredentialConfigured(true)
                .clientCredentialVerifier("{sha256}active")
                .clientCredentialVerifiers(values("{sha256}active {sha256}retiring"))
                .grantTypes(values("client_credentials"))
                .responseTypes(Collections.singleton("code"))
                .redirectUris(Collections.singleton("https://client.example.com/callback"))
                .postLogoutRedirectUris(Collections.singleton("https://client.example.com/logout"))
                .scopes(values("openid profile"))
                .pkceRequired(false)
                .authorizationCodeTtlSeconds(300L)
                .accessTokenTtlSeconds(3600L)
                .refreshTokenTtlSeconds(86400L)
                .idTokenTtlSeconds(3600L)
                .build();
        stub("multi-secret", snapshot);

        RegisteredClient client = repository.findByClientId("multi-secret");

        assertEquals(values("{sha256}active {sha256}retiring"), client.clientSecretHashes());
    }

    @Test
    void mapsDatabaseSnapshotOidcPolicyIntoSparkIamClient() {
        Map<String, Object> jwks = new LinkedHashMap<>();
        jwks.put("keys", Collections.singletonList(Collections.singletonMap("kty", "EC")));
        RegisteredClientSnapshot snapshot = RegisteredClientSnapshot.builder()
                .applicationId(ApplicationId.of("oidc-service"))
                .tenantId(TenantId.of("tenant-a"))
                .registrationId("1")
                .applicationName("OIDC Service")
                .applicationType("server")
                .clientUri("https://client.example.com")
                .applicationEnabled(true)
                .clientEnabled(true)
                .clientCredentialConfigured(true)
                .clientCredentialVerifier("{sha256}active")
                .clientCredentialVerifiers(Collections.singleton("{sha256}active"))
                .grantTypes(values("authorization_code"))
                .responseTypes(Collections.singleton("code"))
                .redirectUris(Collections.singleton("https://client.example.com/callback"))
                .scopes(values("openid"))
                .pkceRequired(false)
                .authorizationCodeTtlSeconds(300L)
                .accessTokenTtlSeconds(3600L)
                .refreshTokenTtlSeconds(86400L)
                .idTokenTtlSeconds(3600L)
                .idTokenSignedResponseAlgorithm("ES256")
                .subjectType("public")
                .tokenEndpointAuthenticationMethod("client_secret_post")
                .jwks(jwks)
                .requireAuthTime(Boolean.TRUE)
                .defaultMaxAgeSeconds(300L)
                .defaultAcrValues(values("urn:spark-iam:acr:mfa"))
                .build();
        stub("oidc-service", snapshot);

        RegisteredClient client = repository.findByClientId("oidc-service");

        assertEquals("ES256", client.idTokenSignedResponseAlgorithm());
        assertEquals("public", client.subjectType());
        assertTrue(client.requireAuthTime());
        assertEquals(300L, client.defaultMaxAge().getSeconds());
        assertEquals(values("urn:spark-iam:acr:mfa"), client.defaultAcrValues());
        assertTrue(client.jwks().containsKey("keys"));
    }

    @Test
    void rejectsSparkIamSupportedJwsAlgorithmsOutsideApolloClientPolicy() {
        RegisteredClientSnapshot snapshot = RegisteredClientSnapshot.builder()
                .applicationId(ApplicationId.of("rs384-service"))
                .tenantId(TenantId.of("tenant-a"))
                .registrationId("1")
                .applicationName("RS384 Service")
                .applicationType("server")
                .clientUri("https://client.example.com")
                .applicationEnabled(true)
                .clientEnabled(true)
                .clientCredentialConfigured(true)
                .clientCredentialVerifier("{sha256}active")
                .clientCredentialVerifiers(Collections.singleton("{sha256}active"))
                .grantTypes(values("authorization_code"))
                .responseTypes(Collections.singleton("code"))
                .redirectUris(Collections.singleton("https://client.example.com/callback"))
                .scopes(values("openid"))
                .pkceRequired(false)
                .authorizationCodeTtlSeconds(300L)
                .accessTokenTtlSeconds(3600L)
                .refreshTokenTtlSeconds(86400L)
                .idTokenTtlSeconds(3600L)
                .idTokenSignedResponseAlgorithm("RS384")
                .subjectType("public")
                .tokenEndpointAuthenticationMethod("client_secret_post")
                .requireAuthTime(Boolean.TRUE)
                .defaultMaxAgeSeconds(300L)
                .build();
        stub("rs384-service", snapshot);

        assertRejected("rs384-service", "client algorithm is not supported");
    }

    void mapsRemoteJwksUriAndPrivateKeyJwtAuthenticationMethod() {
        Map<String, Object> jwks = new LinkedHashMap<>();
        jwks.put("keys", Collections.singletonList(Collections.singletonMap("kty", "RSA")));
        RegisteredClientSnapshot snapshot = RegisteredClientSnapshot.builder()
                .applicationId(ApplicationId.of("pkjwt-service"))
                .tenantId(TenantId.of("tenant-a"))
                .registrationId("1")
                .applicationName("PKJWT Service")
                .applicationType("server")
                .clientUri("https://client.example.com")
                .applicationEnabled(true)
                .clientEnabled(true)
                .clientCredentialConfigured(true)
                .clientCredentialVerifier("{sha256}active")
                .clientCredentialVerifiers(Collections.singleton("{sha256}active"))
                .grantTypes(values("authorization_code"))
                .responseTypes(Collections.singleton("code"))
                .redirectUris(Collections.singleton("https://client.example.com/callback"))
                .scopes(values("openid"))
                .pkceRequired(false)
                .authorizationCodeTtlSeconds(300L)
                .accessTokenTtlSeconds(3600L)
                .refreshTokenTtlSeconds(86400L)
                .idTokenTtlSeconds(3600L)
                .idTokenSignedResponseAlgorithm("RS256")
                .subjectType("public")
                .tokenEndpointAuthenticationSigningAlgorithm("RS256")
                .tokenEndpointAuthenticationMethod("private_key_jwt")
                .jwksUri("https://keys.example.com/jwks.json")
                .jwks(jwks)
                .requireAuthTime(Boolean.TRUE)
                .defaultMaxAgeSeconds(300L)
                .defaultAcrValues(values("urn:spark-iam:acr:mfa"))
                .build();
        stub("pkjwt-service", snapshot);

        RegisteredClient client = repository.findByClientId("pkjwt-service");

        assertEquals("private_key_jwt", client.clientAuthenticationMethod());
        assertEquals("https://keys.example.com/jwks.json", client.jwksUri());
        assertTrue(client.jwks().containsKey("keys"));
    }

    @Test
    void serverClientWithPrivateKeyJwtAndNoPublishedKeysIsRejected() {
        RegisteredClientSnapshot snapshot = RegisteredClientSnapshot.builder()
                .applicationId(ApplicationId.of("pkjwt-bare"))
                .tenantId(TenantId.of("tenant-a"))
                .registrationId("1")
                .applicationName("PKJWT Bare")
                .applicationType("server")
                .clientUri("https://client.example.com")
                .applicationEnabled(true)
                .clientEnabled(true)
                .clientCredentialConfigured(true)
                .clientCredentialVerifier("{sha256}active")
                .clientCredentialVerifiers(Collections.singleton("{sha256}active"))
                .grantTypes(values("authorization_code"))
                .responseTypes(Collections.singleton("code"))
                .redirectUris(Collections.singleton("https://client.example.com/callback"))
                .scopes(values("openid"))
                .pkceRequired(false)
                .authorizationCodeTtlSeconds(300L)
                .accessTokenTtlSeconds(3600L)
                .refreshTokenTtlSeconds(86400L)
                .idTokenTtlSeconds(3600L)
                .idTokenSignedResponseAlgorithm("RS256")
                .subjectType("public")
                .tokenEndpointAuthenticationMethod("private_key_jwt")
                .build();
        stub("pkjwt-bare", snapshot);

        assertRejected("pkjwt-bare", "private_key_jwt requires published public keys");
    }

    @Test
    void serverClientCanRequireS256PkceForBffAuthorizationCodeFlow() {
        stub("master", snapshot("master", "server", true, true, "{sha256}derived-verifier",
                "authorization_code refresh_token", true, "S256", true));

        RegisteredClient client = repository.findByClientId("master");

        assertEquals("client_secret_post", client.clientAuthenticationMethod());
        assertTrue(client.requirePkce());
        assertEquals(Collections.singleton("S256"), client.codeChallengeMethods());
    }

    @Test
    void serverClientWithEnabledNonS256PkceIsRejected() {
        stub("master", snapshot("master", "server", true, true, "{sha256}derived-verifier",
                "authorization_code refresh_token", true, "plain", true));

        assertRejected("master", "server client PKCE must use S256 when enabled");
    }

    @Test
    void unknownClientNeverFallsBackToMaster() {
        when(registeredClientSnapshotQuery.findByApplicationId(ApplicationId.of("unknown-client")))
                .thenReturn(Optional.empty());

        assertThrows(RegisteredClientNotFoundException.class,
                () -> repository.findByClientId("unknown-client"));
    }

    @Test
    void disabledApplicationOrClientIsNotRegistered() {
        stub("disabled-app", snapshot("disabled-app", "pc", false, false, null, "authorization_code", true,
                "S256", true));
        stub("disabled-client", snapshot("disabled-client", "pc", true, false, null, "authorization_code", true,
                "S256", false));

        assertRejected("disabled-app", "application is missing or disabled");
        assertRejected("disabled-client", "application is missing or disabled");
    }

    @Test
    void publicClientWithConfiguredCredentialOrNonS256PkceIsRejected() {
        stub("unsafe-client", snapshot("unsafe-client", "wap", true, true, "{sha256}configured",
                "authorization_code client_credentials", true, "plain", true));

        assertRejected("unsafe-client",
                "public client must use authorization_code with PKCE S256 and without a secret");
    }

    /** 查询故障必须向上抛出，不能伪装成客户端不存在。 */
    @Test
    void snapshotQueryFailureIsNotReportedAsNotFound() {
        when(registeredClientSnapshotQuery.findByApplicationId(ApplicationId.of("master")))
                .thenThrow(new IllegalStateException("database unavailable"));

        assertThrows(IllegalStateException.class, () -> repository.findByClientId("master"));
    }

    private void assertRejected(String appId, String reason) {
        RegisteredClientRejectedException exception = assertThrows(RegisteredClientRejectedException.class,
                () -> repository.findByClientId(appId));

        assertEquals(reason, exception.reason());
    }

    @org.junit.jupiter.api.Test
    void protocolPolicyDeniedClientCarriesAFixedReason() {
        com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.ApolloProtocolPolicyService deniedPolicy =
                new com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.ApolloProtocolPolicyService(
                        deniedPolicyProperties(),
                        request -> com.github.sparkzxl.iam.server.policy.ProtocolPolicyDecision.deny("test-policy", "invalid_client", "denied"));
        ApolloRegisteredClientRepository deniedRepository = new ApolloRegisteredClientRepository(
                registeredClientSnapshotQuery,
                new RegisteredClientSnapshotAssembler(new ApolloClientSpecification(),
                        new ApolloTokenPolicyAdapter(), new ClientTenantAdapter()),
                deniedPolicy);
        when(registeredClientSnapshotQuery.findByApplicationId(ApplicationId.of("policy-denied-client")))
                .thenReturn(Optional.of(snapshot("policy-denied-client", "server", true, true,
                        "{sha256}derived-verifier", "client_credentials", false, null, true)));

        RegisteredClientRejectedException exception = assertThrows(RegisteredClientRejectedException.class,
                () -> deniedRepository.findByClientId("policy-denied-client"));

        assertEquals("protocol admission policy denied the client", exception.reason());
    }

    private void stub(String appId, RegisteredClientSnapshot snapshot) {
        when(registeredClientSnapshotQuery.findByApplicationId(ApplicationId.of(appId)))
                .thenReturn(Optional.of(snapshot));
    }

    private com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.ApolloProtocolPolicyProperties deniedPolicyProperties() {
        com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.ApolloProtocolPolicyProperties properties =
                new com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.ApolloProtocolPolicyProperties();
        properties.setEnabled(true);
        properties.setAllowedClients(Collections.singleton("policy-denied-client"));
        return properties;
    }

    private com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.ApolloProtocolPolicyService disabledPolicyService() {
        return new com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.ApolloProtocolPolicyService(
                new com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.ApolloProtocolPolicyProperties(),
                request -> com.github.sparkzxl.iam.server.policy.ProtocolPolicyDecision.allow());
    }

    @Test
    void minimumAcrIsOnlyEnforcedForAllowlistedClients() {
        com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.ApolloProtocolPolicyProperties properties =
                new com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.ApolloProtocolPolicyProperties();
        repository = new ApolloRegisteredClientRepository(registeredClientSnapshotQuery,
                new RegisteredClientSnapshotAssembler(new ApolloClientSpecification(),
                        new ApolloTokenPolicyAdapter(), new ClientTenantAdapter()),
                new com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.ApolloProtocolPolicyService(
                        properties, request -> com.github.sparkzxl.iam.server.policy.ProtocolPolicyDecision.allow()));
        stub("master", snapshotWithMinimumAcr("master"));

        // 灰度清单为空：最低 ACR 被忽略，保持存量客户端行为
        assertNull(repository.findByClientId("master").minimumAcrValue());

        properties.setMinimumAcrAllowedClients(Collections.singleton("master"));
        assertEquals("urn:spark-iam:acr:mfa", repository.findByClientId("master").minimumAcrValue());
        assertEquals(40, (int) repository.findByClientId("master").acrLoaMap()
                .get("urn:example:acr:hardware"));

        properties.setMinimumAcrAllowedClients(Collections.singleton("*"));
        assertEquals("urn:spark-iam:acr:mfa", repository.findByClientId("master").minimumAcrValue());

        properties.setMinimumAcrAllowedClients(Collections.singleton("other-client"));
        assertNull(repository.findByClientId("master").minimumAcrValue());
        // 灰度清单外：自定义 ACR 映射与最低 ACR 一起被忽略
        assertTrue(repository.findByClientId("master").acrLoaMap().isEmpty());
    }

    private RegisteredClientSnapshot snapshotWithMinimumAcr(String appId) {
        return serverSnapshotBuilder(appId)
                .applicationType("pc")
                .grantTypes(values("authorization_code"))
                .responseTypes(Collections.singleton("code"))
                .redirectUris(Collections.singleton("https://client.example.com/callback"))
                .postLogoutRedirectUris(Collections.singleton("https://client.example.com/logout"))
                .scopes(values("openid profile"))
                .pkceRequired(true)
                .codeChallengeMethod("S256")
                .defaultMaxAgeSeconds(300L)
                .defaultAcrValues(Collections.singleton("urn:spark-iam:acr:mfa"))
                .minimumAcrValue("urn:spark-iam:acr:mfa")
                .acrLoaMap(Collections.singletonMap("urn:example:acr:hardware", 40))
                .build();
    }

    private RegisteredClientSnapshot snapshot(String appId, String appType, boolean applicationEnabled,
                                              boolean credentialConfigured, String credentialVerifier, String grants,
                                              boolean pkceEnabled, String pkceMethod, boolean clientEnabled) {
        return snapshot(appId, appType, applicationEnabled, credentialConfigured, credentialVerifier, grants,
                pkceEnabled, pkceMethod, clientEnabled, "https://client.example.com/callback");
    }

    private RegisteredClientSnapshot snapshot(String appId, String appType, boolean applicationEnabled,
                                              boolean credentialConfigured, String credentialVerifier, String grants,
                                              boolean pkceEnabled, String pkceMethod, boolean clientEnabled,
                                              String redirectUri) {
        return serverSnapshotBuilder(appId)
                .applicationType(appType)
                .applicationEnabled(applicationEnabled)
                .clientEnabled(clientEnabled)
                .clientCredentialConfigured(credentialConfigured)
                .clientCredentialVerifier(credentialVerifier)
                .clientCredentialVerifiers(credentialVerifier == null
                        ? Collections.emptySet() : Collections.singleton(credentialVerifier))
                .grantTypes(values(grants))
                .responseTypes(Collections.singleton("code"))
                .redirectUris(Collections.singleton(redirectUri))
                .postLogoutRedirectUris(Collections.singleton("https://client.example.com/logout"))
                .scopes(values("openid profile"))
                .pkceRequired(pkceEnabled)
                .codeChallengeMethod(pkceMethod)
                .build();
    }

    private RegisteredClientSnapshot.RegisteredClientSnapshotBuilder serverSnapshotBuilder(String appId) {
        return RegisteredClientSnapshot.builder()
                .applicationId(ApplicationId.of(appId))
                .tenantId(TenantId.of("tenant-a"))
                .registrationId("1")
                .applicationName(appId + " name")
                .clientUri("https://client.example.com")
                .logoUri("https://client.example.com/logo.png")
                .description("description")
                .applicationEnabled(true)
                .clientEnabled(true)
                .authorizationCodeTtlSeconds(300L)
                .accessTokenTtlSeconds(3600L)
                .refreshTokenTtlSeconds(86400L)
                .idTokenTtlSeconds(3600L);
    }

    private Set<String> values(String values) {
        return new LinkedHashSet<>(Arrays.asList(values.split("[\\s,]+")));
    }

    @Test
    void serverClientWithSparkIamExtensionGrantsAutoIncludesRefreshToken() {
        stub("password-client", snapshot("password-client", "server", true, true, "{sha256}derived-verifier",
                ExtensionOAuth2Grant.EXTENSION_PASSWORD.value(), false, null, true));
        stub("ca-client", snapshot("ca-client", "server", true, true, "{sha256}derived-verifier",
                ExtensionOAuth2Grant.EXTENSION_CA.value(), false, null, true));
        stub("social-client", snapshot("social-client", "server", true, true, "{sha256}derived-verifier",
                ExtensionOAuth2Grant.EXTENSION_SOCIAL_LOGIN_TICKET.value(), false, null, true));

        RegisteredClient passwordClient = repository.findByClientId("password-client");
        RegisteredClient caClient = repository.findByClientId("ca-client");
        RegisteredClient socialClient = repository.findByClientId("social-client");

        assertTrue(passwordClient.grantTypes().contains(ExtensionOAuth2Grant.EXTENSION_PASSWORD.grantType()));
        assertTrue(caClient.grantTypes().contains(ExtensionOAuth2Grant.EXTENSION_CA.grantType()));
        assertTrue(socialClient.grantTypes().contains(SocialLoginTicketGrant.GRANT_TYPE));
        assertTrue(passwordClient.grantTypes().contains(OAuth2Grant.REFRESH_TOKEN));
        assertTrue(caClient.grantTypes().contains(OAuth2Grant.REFRESH_TOKEN));
        assertTrue(socialClient.grantTypes().contains(OAuth2Grant.REFRESH_TOKEN));
    }
}
