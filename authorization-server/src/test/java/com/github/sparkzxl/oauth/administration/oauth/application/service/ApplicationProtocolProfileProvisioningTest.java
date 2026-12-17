package com.github.sparkzxl.oauth.administration.oauth.application.service;

import java.util.Collections;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.*;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClient;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationSecurityPolicy;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ApplicationClientFlowProvisioner;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.oauth.administration.shared.contract.application.AppTypeEnum;
import com.github.sparkzxl.oauth.administration.shared.domain.exception.CreationRequestConflictException;
import com.github.sparkzxl.oauth.administration.shared.domain.service.RequestKeyDeriver;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** 默认 profile 必须复用已保存应用的可信身份，登记失败不得继续初始化客户端。 */
@ExtendWith(MockitoExtension.class)
class ApplicationProtocolProfileProvisioningTest {

    private static final String REQUEST_KEY = "6f0a1e59-2f9b-4c53-a2a1-8a3d0f6b7c11";
    private static final String GENERATED_APP_ID = "AP" + RequestKeyDeriver.unsignedDecimal(
            RequestKeyDeriver.derivation("application:create")
                    .scope("platform-iam")
                    .requestKey(REQUEST_KEY)
                    .build(),
            64);
    @Mock private ApplicationRepository applicationRepository;
    @Mock private ApplicationProtocolProfileRepository applicationProtocolProfileRepository;
    @Mock private ApplicationClientRepository applicationClientRepository;
    @Mock private com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientPolicyRepository applicationClientPolicyRepository;
    @Mock private ApplicationClientSecretRepository applicationClientSecretRepository;
    @Mock private ApplicationMfaRepository applicationMfaRepository;
    @Mock private ApplicationResourceRepository applicationResourceRepository;
    @Mock private ApplicationClientScopeRepository applicationClientScopeRepository;
    @Mock private ApplicationScopeUserRepository applicationScopeUserRepository;
    @Mock private ApplicationSecurityPolicyRepository applicationSecurityPolicyRepository;
    @Mock private ApplicationProvisioningPolicy applicationProvisioningPolicy;
    @Mock private ApplicationClientFlowProvisioner tenantAuthenticationFlowProvisioner;
    @Mock private ApplicationClientAdmissionValidator applicationClientAdmissionValidator;
    @Mock private CurrentTenantProvider currentTenantProvider;
    @InjectMocks private ApplicationServiceImpl service;

    private void prepare() {
        when(currentTenantProvider.currentTenantId()).thenReturn("platform-iam");
        when(applicationProvisioningPolicy.defaultClient(any())).thenReturn(new ApplicationClient());
        when(applicationProvisioningPolicy.defaultScopeCodes(any())).thenReturn(Collections.emptySet());
        when(applicationRepository.save(any())).thenAnswer(invocation -> {
            Application saved = invocation.getArgument(0);
            saved.setCreatedBy(7L);
            return true;
        });
    }
    @Test
    void registersDefaultUsingCurrentTenantRatherThanSubmittedTenant() {
        prepare();
        assertThat(service.save(new ApplicationSaveDTO().setAppType(AppTypeEnum.SERVER.getCode())
                .setTenantId("submitted-tenant")
                .setRequestKey(REQUEST_KEY))).isTrue();
        verify(applicationProtocolProfileRepository).createDefault(GENERATED_APP_ID, "platform-iam", 7L);
        verify(applicationRepository).save(argThat(application -> "platform-iam".equals(application.getTenantId())));
        verify(applicationClientRepository).save(any());
    }

    @Test
    void newApplicationGetsDefaultSecurityPolicyInSameTransaction() {
        prepare();
        assertThat(service.save(new ApplicationSaveDTO().setAppType(AppTypeEnum.SERVER.getCode())
                .setRequestKey(REQUEST_KEY))).isTrue();

        org.mockito.ArgumentCaptor<ApplicationSecurityPolicy> captor =
                org.mockito.ArgumentCaptor.forClass(ApplicationSecurityPolicy.class);
        verify(applicationSecurityPolicyRepository).save(captor.capture());
        ApplicationSecurityPolicy policy = captor.getValue();
        assertThat(policy.getAppId()).isEqualTo(GENERATED_APP_ID);
        assertThat(policy.getTenantId()).isEqualTo("platform-iam");
        assertThat(policy.getClientAuthMaxAttempts()).isEqualTo(5);
        assertThat(policy.getCredentialAuthMaxAttempts()).isEqualTo(5);
        assertThat(policy.getAttemptWindowSeconds()).isEqualTo(900);
        assertThat(policy.getLockDurationSeconds()).isEqualTo(900);
    }

    @Test
    void publicAuthorizationCodeCallbackKeepsGrantRestrictedToAuthorizationCode() {
        prepare();
        assertThat(service.save(new ApplicationSaveDTO().setAppType("pc")
                .setRedirectUri("http://172.16.22.191:3000/callback")
                .setRequestKey(REQUEST_KEY)
                .setLogoutRedirectUri("http://172.16.22.191:3000/logout-callback"))).isTrue();
        verify(applicationClientRepository).save(argThat(client ->
                "authorization_code".equals(client.getGrantTypes())
                        && Boolean.TRUE.equals(client.getEnablePkce())
                        && "S256".equals(client.getCodeChallengeMethod())));
    }

    @Test
    void serverAuthorizationCodeCallbackAddsRefreshTokenForTrustedClient() {
        prepare();
        assertThat(service.save(new ApplicationSaveDTO().setAppType("server")
                .setRedirectUri("http://172.16.22.191:3000/callback")
                .setRequestKey(REQUEST_KEY)
                .setLogoutRedirectUri("http://172.16.22.191:3000/logout-callback"))).isTrue();
        verify(applicationClientRepository).save(argThat(client ->
                "authorization_code refresh_token".equals(client.getGrantTypes())));
    }
    @Test
    void failsApplicationCreationWhenDefaultRegistrationFails() {
        prepare();
        doThrow(new IllegalStateException("profile persistence rejected"))
                .when(applicationProtocolProfileRepository).createDefault(GENERATED_APP_ID, "platform-iam", 7L);
        assertThatThrownBy(() -> service.save(new ApplicationSaveDTO().setAppType(AppTypeEnum.SERVER.getCode())
                .setRequestKey(REQUEST_KEY)))
                .isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(applicationClientRepository, tenantAuthenticationFlowProvisioner);
    }

    @Test
    void customIdIsTrimmedAndSharedByAllDependentProvisioningWithoutSequenceAllocation() {
        when(currentTenantProvider.currentTenantId()).thenReturn("platform-iam");
        when(applicationProvisioningPolicy.defaultClient(any())).thenAnswer(invocation ->
                new ApplicationClient().setAppId(((Application) invocation.getArgument(0)).getAppId()));
        when(applicationProvisioningPolicy.defaultScopeCodes(any())).thenReturn(Collections.emptySet());
        when(applicationRepository.save(any())).thenReturn(true);
        assertThat(service.save(new ApplicationSaveDTO().setAppType(AppTypeEnum.SERVER.getCode())
                .setTenantId("submitted-tenant")
                .setRequestKey(REQUEST_KEY)
                .setAppId("  apollo-iam-introspection  "))).isTrue();
        verify(applicationRepository).existsByAppIdGlobally("apollo-iam-introspection");
        verify(applicationRepository).save(argThat(app -> "apollo-iam-introspection".equals(app.getAppId())));
        verify(applicationClientRepository).save(argThat(client -> "apollo-iam-introspection".equals(client.getAppId())));
        verify(applicationProtocolProfileRepository).createDefault(eq("apollo-iam-introspection"), eq("platform-iam"), any());
        verify(applicationClientScopeRepository).replaceByAppId("platform-iam", "apollo-iam-introspection", Collections.emptySet());
        verify(applicationProvisioningPolicy).defaultMfa("apollo-iam-introspection");
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.NullAndEmptySource
    @org.junit.jupiter.params.provider.ValueSource(strings = {"   "})
    void absentOrBlankIdKeepsAutomaticGeneration(String requested) {
        prepare();
        assertThat(service.save(new ApplicationSaveDTO().setAppType(AppTypeEnum.SERVER.getCode())
                .setRequestKey(REQUEST_KEY))).isTrue();
        verify(applicationRepository).existsByAppIdGlobally(GENERATED_APP_ID);
        verify(applicationRepository).save(argThat(app -> GENERATED_APP_ID.equals(app.getAppId())));
    }

    @Test
    void blankAutomaticIdRequiresStableRequestKey() {
        when(currentTenantProvider.currentTenantId()).thenReturn("platform-iam");
        assertThatThrownBy(() -> service.save(new ApplicationSaveDTO()
                .setAppType(AppTypeEnum.SERVER.getCode())))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Idempotency-Key");
        verifyNoInteractions(applicationRepository, applicationProvisioningPolicy,
                applicationClientRepository, applicationProtocolProfileRepository);
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"AP123", "ap123", "App", "app_id", "app/id", "-app",
            "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"})
    void invalidOrReservedCustomIdFailsBeforeAnyWrite(String requested) {
        when(currentTenantProvider.currentTenantId()).thenReturn("platform-iam");
        assertThatThrownBy(() -> service.save(new ApplicationSaveDTO().setAppType(AppTypeEnum.SERVER.getCode())
                .setAppId(requested)))
                .isInstanceOf(RuntimeException.class);
        verifyNoInteractions(applicationRepository, applicationProvisioningPolicy,
                applicationClientRepository, applicationProtocolProfileRepository);
    }

    @Test
    void globalConflictFailsBeforeProvisioningWithoutFallingBackToGeneratedId() {
        when(applicationRepository.existsByAppIdGlobally("taken-id")).thenReturn(true);
        when(currentTenantProvider.currentTenantId()).thenReturn("platform-iam");
        assertThatThrownBy(() -> service.save(new ApplicationSaveDTO().setAppType(AppTypeEnum.SERVER.getCode())
                .setTenantId("another-tenant").setAppId("taken-id")))
                .isInstanceOf(RuntimeException.class).hasMessageContaining("应用标识已被使用");
        verify(applicationRepository, never()).save(any());
        verifyNoInteractions(applicationProvisioningPolicy,
                applicationClientRepository, applicationProtocolProfileRepository);
    }

    @Test
    void generatedCollisionFailsClosedWithoutPartialProvisioning() {
        when(applicationRepository.existsByAppIdGlobally(GENERATED_APP_ID)).thenReturn(true);
        when(currentTenantProvider.currentTenantId()).thenReturn("platform-iam");
        assertThatThrownBy(() -> service.save(new ApplicationSaveDTO().setAppType(AppTypeEnum.SERVER.getCode())
                .setRequestKey(REQUEST_KEY)))
                .isInstanceOf(CreationRequestConflictException.class)
                .hasMessageContaining("该创建请求可能已提交")
                .hasFieldOrPropertyWithValue("resourceId", GENERATED_APP_ID);
        verifyNoInteractions(applicationProvisioningPolicy, applicationClientRepository, applicationProtocolProfileRepository);
    }

    @Test
    void insertConflictStopsAllDependentWritesAndCreationIsTransactional() throws Exception {
        when(applicationProvisioningPolicy.defaultClient(any())).thenReturn(new ApplicationClient());
        when(applicationProvisioningPolicy.defaultScopeCodes(any())).thenReturn(Collections.emptySet());
        when(applicationRepository.save(any())).thenThrow(new IllegalStateException("namespace conflict"));
        when(currentTenantProvider.currentTenantId()).thenReturn("platform-iam");
        assertThatThrownBy(() -> service.save(new ApplicationSaveDTO().setAppType(AppTypeEnum.SERVER.getCode())
                .setAppId("claimed-id")))
                .hasMessage("namespace conflict");
        verifyNoInteractions(applicationProtocolProfileRepository, applicationClientRepository,
                applicationClientSecretRepository, applicationClientScopeRepository,
                applicationMfaRepository, tenantAuthenticationFlowProvisioner);
        org.springframework.transaction.annotation.Transactional transaction = ApplicationServiceImpl.class
                .getMethod("save", ApplicationSaveDTO.class)
                .getAnnotation(org.springframework.transaction.annotation.Transactional.class);
        assertThat(transaction).isNotNull();
        assertThat(transaction.rollbackFor()).contains(Exception.class);
        assertThat(java.util.Arrays.stream(com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationUpdateDTO.class
                .getDeclaredFields()).map(java.lang.reflect.Field::getName)).doesNotContain("appId");
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.NullAndEmptySource
    @org.junit.jupiter.params.provider.ValueSource(strings = {"   "})
    void blankCurrentTenantFailsClosedBeforeAdmissionOrWrite(String tenantId) {
        when(currentTenantProvider.currentTenantId()).thenReturn(tenantId);
        assertThatThrownBy(() -> service.save(new ApplicationSaveDTO().setTenantId("submitted-tenant")))
                .isInstanceOf(RuntimeException.class).hasMessageContaining("租户不能为空");
        verifyNoInteractions(applicationRepository, applicationProvisioningPolicy,
                applicationClientAdmissionValidator, applicationClientRepository,
                applicationProtocolProfileRepository);
    }

    @Test
    void publicClientWithoutRedirectFailsBeforeAppIdResolutionOrAnyWrite() {
        when(currentTenantProvider.currentTenantId()).thenReturn("platform-iam");
        assertThatThrownBy(() -> service.save(new ApplicationSaveDTO().setAppType(AppTypeEnum.PC.getCode())))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("必须配置登录回调");
        verifyNoInteractions(applicationRepository,
                applicationProvisioningPolicy, applicationClientAdmissionValidator,
                applicationClientRepository, applicationProtocolProfileRepository);
    }

    @Test
    void serverLogoutRedirectRequiresLoginRedirect() {
        when(currentTenantProvider.currentTenantId()).thenReturn("platform-iam");
        assertThatThrownBy(() -> service.save(new ApplicationSaveDTO()
                .setAppType(AppTypeEnum.SERVER.getCode())
                .setAppId("server-no-callback")
                .setLogoutRedirectUri("https://example.test/signed-out")))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("注销回调时必须同时配置登录回调");
        verifyNoInteractions(applicationRepository,
                applicationProvisioningPolicy, applicationClientAdmissionValidator,
                applicationClientRepository, applicationProtocolProfileRepository);
    }

    @Test
    void serverWithoutRedirectKeepsNonBrowserProtocolBoundary() {
        when(currentTenantProvider.currentTenantId()).thenReturn("platform-iam");
        when(applicationProvisioningPolicy.defaultClient(any())).thenReturn(new ApplicationClient());
        when(applicationProvisioningPolicy.defaultScopeCodes(any())).thenReturn(Collections.emptySet());
        when(applicationRepository.save(any())).thenReturn(true);

        assertThat(service.save(new ApplicationSaveDTO()
                .setAppType(AppTypeEnum.SERVER.getCode())
                .setAppId("server-no-callback"))).isTrue();

        verify(applicationClientAdmissionValidator).validate(any(), any(), isNull(), any());
        verify(applicationRepository).save(any(Application.class));
        verify(applicationClientRepository).save(any(ApplicationClient.class));
    }
}
