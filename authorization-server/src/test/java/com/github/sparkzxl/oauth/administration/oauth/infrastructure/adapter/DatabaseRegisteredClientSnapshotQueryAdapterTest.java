package com.github.sparkzxl.oauth.administration.oauth.infrastructure.adapter;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientPolicyRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientScopeRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientSecretRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationProtocolProfileRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClient;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientPolicy;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientScope;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientSecret;
import com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredClientSnapshot;
import com.github.sparkzxl.oauth.sharedkernel.application.ApplicationId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 数据库Registered客户端快照查询适配器测试。
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
@ExtendWith(MockitoExtension.class)
class DatabaseRegisteredClientSnapshotQueryAdapterTest {

    @Mock
    private ApplicationRepository applicationRepository;
    @Mock
    private ApplicationClientRepository applicationClientRepository;
    @Mock
    private ApplicationClientScopeRepository applicationClientScopeRepository;
    @Mock
    private ApplicationClientSecretRepository applicationClientSecretRepository;
    @Mock
    private ApplicationClientPolicyRepository applicationClientPolicyRepository;
    @Mock
    private ApplicationProtocolProfileRepository applicationProtocolProfileRepository;

    private DatabaseRegisteredClientSnapshotQueryAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new DatabaseRegisteredClientSnapshotQueryAdapter(applicationRepository, applicationClientRepository,
                applicationClientScopeRepository, applicationClientSecretRepository, applicationClientPolicyRepository,
                applicationProtocolProfileRepository);
    }

    @Test
    void buildsSnapshotFromMigratedScopesAndUsableSecretVerifiers() {
        Application application = new Application().setId(2L).setAppId("service").setTenantId("tenant-a")
                .setAppName("Service").setAppType("server").setStatus(Boolean.TRUE);
        when(applicationRepository.getByAppId("service")).thenReturn(application);
        when(applicationProtocolProfileRepository.findByAppId("service")).thenReturn(
                java.util.Optional.of(new com.github.sparkzxl.oauth.administration.shared.contract.application
                        .ApplicationProtocolProfileSnapshot("service", "tenant-a",
                        com.github.sparkzxl.oauth.administration.shared.contract.application
                                .ApplicationProtocolProfileType.APOLLO_PROJECTED, 1L,
                        Arrays.asList(
                                new com.github.sparkzxl.oauth.administration.shared.contract.application
                                        .ApplicationResourceBindingSnapshot("https://api.example.test/orders",
                                        null, 1L),
                                new com.github.sparkzxl.oauth.administration.shared.contract.application
                                        .ApplicationResourceBindingSnapshot("https://api.example.test/refunds",
                                        "https://audience.example.test", 2L)), false, false)));
        when(applicationClientRepository.getByAppIdForProtocol("service")).thenReturn(
                new ApplicationClient().setAppId("service").setTenantId("tenant-a")
                        .setAvailable(Boolean.TRUE).setGrantTypes("client_credentials")
                        .setResponseTypes("code").setEnablePkce(Boolean.FALSE));
        when(applicationClientScopeRepository.listByAppIdForProtocol("service"))
                .thenReturn(Collections.<ApplicationClientScope>emptyList());
        when(applicationClientSecretRepository.listUsableByAppIdForProtocol(eq("service"), any(LocalDateTime.class)))
                .thenReturn(Collections.<ApplicationClientSecret>emptyList());

        RegisteredClientSnapshot snapshot = adapter.findByApplicationId(ApplicationId.of("service"))
                .orElseThrow(() -> new AssertionError("snapshot must exist"));

        assertEquals(new LinkedHashSet<>(Arrays.asList("https://api.example.test/orders",
                        "https://api.example.test/refunds")), snapshot.getResourceIndicators(),
                "绑定资源必须进入客户端快照，运行期才可能校验 resource ∈ 绑定集合");
    }

    @Test
    void keepsEmptyResourceIndicatorsWhenNoProfileIsRegistered() {
        Application application = new Application().setId(3L).setAppId("legacy").setTenantId("tenant-a")
                .setAppName("Legacy").setAppType("server").setStatus(Boolean.TRUE);
        when(applicationRepository.getByAppId("legacy")).thenReturn(application);
        when(applicationProtocolProfileRepository.findByAppId("legacy"))
                .thenReturn(java.util.Optional.empty());
        when(applicationClientRepository.getByAppIdForProtocol("legacy")).thenReturn(
                new ApplicationClient().setAppId("legacy").setTenantId("tenant-a")
                        .setAvailable(Boolean.TRUE).setGrantTypes("authorization_code")
                        .setResponseTypes("code").setEnablePkce(Boolean.TRUE));
        when(applicationClientScopeRepository.listByAppIdForProtocol("legacy"))
                .thenReturn(Collections.<ApplicationClientScope>emptyList());
        when(applicationClientSecretRepository.listUsableByAppIdForProtocol(eq("legacy"), any(LocalDateTime.class)))
                .thenReturn(Collections.<ApplicationClientSecret>emptyList());

        RegisteredClientSnapshot snapshot = adapter.findByApplicationId(ApplicationId.of("legacy"))
                .orElseThrow(() -> new AssertionError("snapshot must exist"));

        assertTrue(snapshot.getResourceIndicators().isEmpty(),
                "未登记 profile 的存量应用不得被拒绝，只是不允许指定 resource");
    }

    @Test
    void buildsSnapshotWithExistingFixtures() {
        Application application = new Application().setId(2L).setAppId("service").setTenantId("tenant-a")
                .setAppName("Service").setAppType("server").setStatus(Boolean.TRUE);
        when(applicationRepository.getByAppId("service")).thenReturn(application);
        when(applicationClientRepository.getByAppIdForProtocol("service")).thenReturn(new ApplicationClient().setAppId("service")
                .setTenantId("tenant-a").setAvailable(Boolean.TRUE).setGrantTypes("client_credentials")
                .setResponseTypes("code").setEnablePkce(Boolean.FALSE));
        when(applicationClientScopeRepository.listByAppIdForProtocol("service")).thenReturn(Arrays.asList(
                new ApplicationClientScope().setTenantId("tenant-a").setScopeCode("openid"),
                new ApplicationClientScope().setTenantId("tenant-b").setScopeCode("foreign")));
        when(applicationClientSecretRepository.listUsableByAppIdForProtocol(eq("service"), any(LocalDateTime.class)))
                .thenReturn(Arrays.asList(
                        new ApplicationClientSecret().setTenantId("tenant-a").setSecretHash("{sha256}active"),
                        new ApplicationClientSecret().setTenantId("tenant-a").setSecretHash("{sha256}retiring"),
                        new ApplicationClientSecret().setTenantId("tenant-b").setSecretHash("{sha256}foreign")));
        when(applicationClientPolicyRepository.getByAppIdForProtocol("service")).thenReturn(
                new ApplicationClientPolicy().setTenantId("tenant-a").setAppId("service")
                        .setIdTokenSignedResponseAlg("ES256").setSubjectType("public")
                        .setJwks("{\"keys\":[{\"kty\":\"EC\",\"x\":\"x\",\"y\":\"y\"}]}")
                        .setRequireAuthTime(Boolean.TRUE).setDefaultMaxAgeSeconds(300)
                        .setDefaultAcrValues("urn:spark-iam:acr:mfa")
                        .setMinimumAcrValue("urn:spark-iam:acr:mfa"));

        RegisteredClientSnapshot snapshot = adapter.findByApplicationId(ApplicationId.of("service"))
                .orElseThrow(AssertionError::new);

        assertEquals(new LinkedHashSet<>(Arrays.asList("{sha256}active", "{sha256}retiring")),
                snapshot.getClientCredentialVerifiers());
        assertEquals("{sha256}active", snapshot.getClientCredentialVerifier());
        assertEquals(new LinkedHashSet<>(java.util.Collections.singleton("openid")), snapshot.getScopes());
        assertEquals("ES256", snapshot.getIdTokenSignedResponseAlgorithm());
        assertEquals(300L, snapshot.getDefaultMaxAgeSeconds());
        assertEquals("urn:spark-iam:acr:mfa", snapshot.getMinimumAcrValue());
        assertTrue(snapshot.getJwks().containsKey("keys"));
        assertNull(snapshot.getJwksUri());
        assertFalse(java.util.Arrays.stream(RegisteredClientSnapshot.class.getDeclaredFields())
                .anyMatch(field -> field.getName().toLowerCase().contains("secret")));
        verify(applicationRepository, times(1)).getByAppId("service");
        // 协议快照必须走"可短 TTL 复用"的客户端行读取，管理端实时读取不参与协议链路。
        verify(applicationClientRepository, times(1)).getByAppIdForProtocol("service");
        verify(applicationClientScopeRepository, times(1)).listByAppIdForProtocol("service");
        verify(applicationClientSecretRepository, times(1))
                .listUsableByAppIdForProtocol(eq("service"), any(LocalDateTime.class));
        verify(applicationClientPolicyRepository, times(1)).getByAppIdForProtocol("service");
    }

    @Test
    void rejectsAClientWhoseTenantDoesNotMatchTheApplication() {
        when(applicationRepository.getByAppId("service")).thenReturn(new Application().setAppId("service")
                .setTenantId("tenant-a"));
        when(applicationClientRepository.getByAppIdForProtocol("service")).thenReturn(new ApplicationClient().setAppId("service")
                .setTenantId("tenant-b"));

        assertFalse(adapter.findByApplicationId(ApplicationId.of("service")).isPresent());
    }

    @Test
    void neverCarriesLegacyClientTokenTtlColumnsInTheRuntimeSnapshot() {
        when(applicationRepository.getByAppId("service")).thenReturn(new Application().setAppId("service")
                .setTenantId("tenant-a"));
        when(applicationClientRepository.getByAppIdForProtocol("service")).thenReturn(new ApplicationClient()
                .setAppId("service").setTenantId("tenant-a").setAvailable(Boolean.TRUE)
                .setGrantTypes("client_credentials").setResponseTypes("code"));

        RegisteredClientSnapshot snapshot = adapter.findByApplicationId(ApplicationId.of("service"))
                .orElseThrow(AssertionError::new);

        assertNull(snapshot.getAuthorizationCodeTtlSeconds());
        assertNull(snapshot.getAccessTokenTtlSeconds());
        assertNull(snapshot.getRefreshTokenTtlSeconds());
        assertNull(snapshot.getIdTokenTtlSeconds());
    }

    @Test
    void rejectsPolicyWithPrivateJwkOrUnverifiedRemoteJwksUri() {
        when(applicationRepository.getByAppId("service")).thenReturn(new Application().setAppId("service")
                .setTenantId("tenant-a"));
        when(applicationClientRepository.getByAppIdForProtocol("service")).thenReturn(new ApplicationClient().setAppId("service")
                .setTenantId("tenant-a"));
        when(applicationClientPolicyRepository.getByAppIdForProtocol("service")).thenReturn(
                new ApplicationClientPolicy().setTenantId("tenant-a").setAppId("service")
                        .setJwks("{\"keys\":[{\"kty\":\"RSA\",\"d\":\"private\"}]}"));

        assertFalse(adapter.findByApplicationId(ApplicationId.of("service")).isPresent());
    }

    @Test
    void carriesClientAcrLoaMapIntoTheSnapshot() {
        when(applicationRepository.getByAppId("service")).thenReturn(new Application().setAppId("service")
                .setTenantId("tenant-a"));
        when(applicationClientRepository.getByAppIdForProtocol("service")).thenReturn(new ApplicationClient().setAppId("service")
                .setTenantId("tenant-a"));
        when(applicationClientPolicyRepository.getByAppIdForProtocol("service")).thenReturn(
                new ApplicationClientPolicy().setTenantId("tenant-a").setAppId("service")
                        .setAcrLoaMap("{\"urn:example:acr:hardware\":40}"));

        RegisteredClientSnapshot snapshot = adapter.findByApplicationId(ApplicationId.of("service"))
                .orElseThrow(AssertionError::new);

        assertEquals(40, (int) snapshot.getAcrLoaMap().get("urn:example:acr:hardware"));
    }

    @Test
    void rejectsClientWhoseAcrLoaMapIsMalformed() {
        when(applicationRepository.getByAppId("service")).thenReturn(new Application().setAppId("service")
                .setTenantId("tenant-a"));
        when(applicationClientRepository.getByAppIdForProtocol("service")).thenReturn(new ApplicationClient().setAppId("service")
                .setTenantId("tenant-a"));
        when(applicationClientPolicyRepository.getByAppIdForProtocol("service")).thenReturn(
                new ApplicationClientPolicy().setTenantId("tenant-a").setAppId("service")
                        .setAcrLoaMap("{\"urn:example:acr:hardware\":\"high\"}"));

        // 非法映射必须 fail-closed，不能退化成"无映射"而静默放宽强度判定
        assertFalse(adapter.findByApplicationId(ApplicationId.of("service")).isPresent());
    }

    @Test
    void acceptsPrivateKeyJwtPolicyAndCarriesJwksUriWhenConfigured() {
        when(applicationRepository.getByAppId("service")).thenReturn(new Application().setAppId("service")
                .setTenantId("tenant-a"));
        when(applicationClientRepository.getByAppIdForProtocol("service")).thenReturn(new ApplicationClient().setAppId("service")
                .setTenantId("tenant-a"));
        when(applicationClientSecretRepository.listUsableByAppIdForProtocol(eq("service"), any(LocalDateTime.class)))
                .thenReturn(Collections.singletonList(
                        new ApplicationClientSecret().setTenantId("tenant-a").setSecretHash("{sha256}active")));
        when(applicationClientScopeRepository.listByAppIdForProtocol("service"))
                .thenReturn(Collections.singletonList(new ApplicationClientScope().setTenantId("tenant-a").setScopeCode("openid")));
        when(applicationClientPolicyRepository.getByAppIdForProtocol("service")).thenReturn(
                new ApplicationClientPolicy().setTenantId("tenant-a").setAppId("service")
                        .setTokenEndpointAuthMethod("private_key_jwt")
                        .setJwksUri("https://keys.example.com/jwks.json"));

        RegisteredClientSnapshot snapshot = adapter.findByApplicationId(ApplicationId.of("service"))
                .orElseThrow(AssertionError::new);

        assertEquals("private_key_jwt", snapshot.getTokenEndpointAuthenticationMethod());
        assertEquals("https://keys.example.com/jwks.json", snapshot.getJwksUri());
        // 远程 jwks_uri 不再导致快照失败关闭；内联 jwks 在运行时获取前保持为空
        assertTrue(snapshot.getJwks().isEmpty());
    }
}
