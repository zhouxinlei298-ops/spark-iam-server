package com.github.sparkzxl.oauth.administration.principal.interfaces.http;

import com.github.sparkzxl.oauth.administration.principal.application.port.PublicAccountChallengeVerifier;
import com.github.sparkzxl.oauth.administration.principal.application.port.PublicAccountRecoveryContact;
import com.github.sparkzxl.oauth.administration.principal.application.port.PublicAccountOperationJournal;
import com.github.sparkzxl.oauth.administration.principal.application.model.PublicAccountOperationResult;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.config.ApolloDeploymentProperties;
import java.time.Duration;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.principal.application.service.PasswordResetSecurityService;
import com.github.sparkzxl.oauth.administration.principal.application.service.PublicAccountRequestRateLimiter;
import com.github.sparkzxl.oauth.administration.principal.application.service.PublicRegistrationApplicationService;
import com.github.sparkzxl.oauth.administration.principal.application.service.PublicRegistrationAuditPublisher;
import com.github.sparkzxl.oauth.administration.principal.application.service.PublicRegistrationStateStore;
import com.github.sparkzxl.oauth.administration.principal.application.service.PublicRegistrationVerificationDelivery;
import com.github.sparkzxl.oauth.administration.principal.application.service.PublicSelfRegistrationUserService;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter.PublicAccountClientAddressResolver;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.config.PublicAccountClientAddressProperties;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import com.github.sparkzxl.oauth.administration.principal.application.model.PublicPasswordResetCompleteDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PublicPasswordResetStartDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PublicRegistrationCompleteDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PublicRegistrationStartDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.PublicTenantAuthPolicyView;
import com.github.sparkzxl.oauth.administration.platform.application.service.PersistentSessionCeilingService;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantAuthPageAppearanceResolver;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantAuthPolicyApplicationService;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantInfoRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantLoginPolicyRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantInfo;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantLoginPolicy;
import com.github.sparkzxl.oauth.administration.authentication.interfaces.PublicTenantAuthPolicyController;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantLoginMethod;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestLocalContextScope;
import com.github.sparkzxl.oauth.administration.support.TenantAuthPolicyTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 公开注册Controller测试。
 *
 * @author zhouxinlei
 * @since 2026-08-30
 */
@ExtendWith(MockitoExtension.class)
/**
 * <p>
 * 匿名注册与密码重置接口测试
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-26 22:30:00
 */
class PublicRegistrationControllerTest {
    private static final String TENANT = "master";
    private static final String EMAIL = "user@example.test";
    private static final String USERNAME = "alice";

    @Mock
    private TenantInfoRepository tenantInfoRepository;
    @Mock
    private TenantLoginPolicyRepository policyRepository;
    @Mock
    private TenantAuthPageAppearanceResolver appearanceResolver;
    @Mock
    private UserRepository userRepository;
    @Mock
    private PublicRegistrationStateStore stateStore;
    @Mock
    private PublicRegistrationVerificationDelivery delivery;
    @Mock
    private PublicRegistrationAuditPublisher auditPublisher;
    @Mock
    private PasswordResetSecurityService resetSecurityService;
    @Mock
    private PublicAccountRequestRateLimiter rateLimiter;
    @Mock
    private PublicSelfRegistrationUserService selfRegistrationUserService;

    @Mock
    private PublicAccountChallengeVerifier challengeVerifier;
    @Mock
    private PublicAccountRecoveryContact recoveryContacts;

    @Mock
    private PublicAccountBrowserAccess browserAccess;

    @Mock
    private PublicAccountOperationJournal operations;

    @Mock
    private com.github.sparkzxl.oauth.administration.principal.application.port.PublicPasswordResetCommit resetCommit;

    private PublicRegistrationApplicationService applicationService;
    private PublicRegistrationController controller;
    private PublicTenantAuthPolicyController policyController;

    /**
     * 构建聚合应用服务与薄 HTTP 接口，保持业务行为在应用层测试。
     */
    @BeforeEach
    void setUp() {
        applicationService = new PublicRegistrationApplicationService(
                TenantAuthPolicyTestSupport.projectionProvider(tenantInfoRepository, policyRepository),
                userRepository, stateStore, delivery, auditPublisher, resetCommit, rateLimiter,
                selfRegistrationUserService, challengeVerifier, recoveryContacts, operations);
        org.mockito.Mockito.lenient().when(operations.execute(any(), any())).thenAnswer(call -> {
            java.util.function.LongFunction<PublicAccountOperationResult> mutation = call.getArgument(1);
            return mutation.apply(1L);
        });
        controller = new PublicRegistrationController(applicationService,
                new PublicAccountClientAddressResolver(new PublicAccountClientAddressProperties()),
                new RequestLocalContextScope(), browserAccess);
        // 此组仅验证业务编排；真实浏览器绑定另由 HTTP/Redis 专项测试覆盖。
        org.mockito.Mockito.lenient().when(browserAccess.authorize(any(), any(), any(), any(), any()))
                .thenReturn(Optional.of(java.util.Collections.emptyMap()));
        org.mockito.Mockito.lenient().when(browserAccess.finish(any(), any())).thenAnswer(call -> call.getArgument(0));
        org.mockito.Mockito.lenient().when(browserAccess.initialize(any(), any(), any(), any(), any()))
                .thenAnswer(call -> call.getArgument(1));
        ApolloDeploymentProperties ssoProperties = new ApolloDeploymentProperties();
        ssoProperties.getSso().getHardLimits().setMaxLifetimeCeiling(Duration.ofHours(24));
        policyController = new PublicTenantAuthPolicyController(new TenantAuthPolicyApplicationService(
                TenantAuthPolicyTestSupport.projectionProvider(tenantInfoRepository, policyRepository),
                new PersistentSessionCeilingService(ssoProperties), appearanceResolver,
                new io.micrometer.core.instrument.simple.SimpleMeterRegistry()));
    }

    /** 未配置挑战时，即使调用者直接请求发码也不会创建验证码或投递。 */
    @Test
    void unavailableChallengeNeverDeliversRegistrationCode() {
        activeTenant();
        when(policyRepository.findActiveByTenantId(TENANT))
                .thenReturn(Optional.of(policy("SELF_SERVICE", "email", null)));
        allowAccountAction("registration-code", EMAIL, 3);

        applicationService.issueRegistrationCode(TENANT, "00000000-0000-0000-0000-000000000001", EMAIL, "", "127.0.0.1");

        assertThat(controller.policy(TENANT).getBody()).containsEntry("deliveryAvailable", false);
        verifyNoInteractions(stateStore, delivery, selfRegistrationUserService);
    }

    /** 密码重置与注册遵循相同关闭决策，未知账号也不触发投递。 */
    @Test
    void unavailableChallengeNeverDeliversPasswordResetCode() {
        activeTenant();
        when(policyRepository.findActiveByTenantId(TENANT))
                .thenReturn(Optional.of(policy("SELF_SERVICE", "email", "email")));
        allowAccountAction("reset-code", EMAIL, 3);

        applicationService.resetCode(TENANT, "f24b1a2e-1ca6-4e32-bf2d-2e1873172175", EMAIL, "", "127.0.0.1");

        verifyNoInteractions(stateStore, delivery, userRepository, resetSecurityService);
    }

    /** 挑战供应商超时或异常同样失败关闭，不把验证异常降级为投递许可。 */
    @Test
    void challengeFailureNeverDeliversRegistrationCode() {
        activeTenant();
        when(policyRepository.findActiveByTenantId(TENANT))
                .thenReturn(Optional.of(policy("SELF_SERVICE", "email", null)));
        allowAccountAction("registration-code", EMAIL, 3);
        when(challengeVerifier.verify(anyString(), anyString(), anyString(), anyString(), anyString(), anyString()))
                .thenThrow(new IllegalStateException("challenge unavailable"));

        applicationService.issueRegistrationCode(TENANT, "00000000-0000-0000-0000-000000000001", EMAIL, "invalid", "127.0.0.1");

        verifyNoInteractions(stateStore, delivery, selfRegistrationUserService);
    }

    /** 密码注册按既有 tenant_login_policy 公开，不因邮件通道关闭而隐藏。 */
    @Test
    void passwordRegistrationPolicyAndStartUseExistingTenantPolicy() {
        activeTenant();
        when(policyRepository.findActiveByTenantId(TENANT))
                .thenReturn(Optional.of(policy("SELF_SERVICE", "password", null)));
        allowAccountAction("registration-start", null, 10);
        when(stateStore.create(TENANT, "password", "registration"))
                .thenReturn("00000000-0000-0000-0000-000000000002");

        ResponseEntity<Map<String, Object>> policy = controller.policy(TENANT);
        PublicRegistrationStartDTO request = new PublicRegistrationStartDTO();
        request.setMethod("password");
        ResponseEntity<Map<String, Object>> start = controller.start(TENANT, request,
                new MockHttpServletRequest());

        assertThat((Collection<?>) policy.getBody().get("methods")).containsExactly("password");
        assertThat(start.getBody()).containsEntry("registrationId",
                "00000000-0000-0000-0000-000000000002");
    }

    /** 密码注册复用受保护流程和既有用户创建边界，激活与审批结果保持不变。 */
    @Test
    void passwordRegistrationCompletesThroughProtectedFlowWithoutVerificationCode() {
        activeTenant();
        when(policyRepository.findActiveByTenantId(TENANT))
                .thenReturn(Optional.of(policy("SELF_SERVICE", "password", null)));
        allowAccountAction("registration-complete", USERNAME, 10);
        PublicRegistrationStateStore.State state = new PublicRegistrationStateStore.State();
        state.tenant = TENANT;
        state.method = "password";
        state.purpose = "registration";
        state.processing = true;
        state.verifierVersion = com.github.sparkzxl.oauth.administration.principal.application.service.PublicAccountRequestVerifier.VERSION;
        state.verifierSalt = java.util.Base64.getEncoder().encodeToString(new byte[32]);
        state.requestVerifier = java.util.Base64.getEncoder().encodeToString(new byte[32]);
        state.expiresAt = System.currentTimeMillis() + 120000;
        when(stateStore.claimPasswordProcessing(eq("00000000-0000-0000-0000-000000000001"), eq(TENANT),
                eq(USERNAME), eq("registration"), eq("password"), anyList())).thenReturn(Optional.of(state));
        when(userRepository.getByTenantIdAndUsername(TENANT, USERNAME)).thenReturn(null);
        stubCreatedUser();

        ResponseEntity<Map<String, Object>> result = controller.complete(TENANT, passwordCompleteRequest(),
                new MockHttpServletRequest());

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(result.getBody()).containsEntry("status", "ACTIVE").containsEntry("nextAction", "LOGIN");
        verify(selfRegistrationUserService).create(TENANT, USERNAME, strongPassword(), true, "2026-01",
                TenantLoginMethod.PASSWORD, "master");
    }

    /** 注册重复按已确认边界明确提示，不再用通用失败掩盖。 */
    @Test
    void passwordRegistrationReportsExistingUsernameExplicitly() {
        activeTenant();
        when(policyRepository.findActiveByTenantId(TENANT))
                .thenReturn(Optional.of(policy("SELF_SERVICE", "password", null)));
        allowAccountAction("registration-complete", USERNAME, 10);
        PublicRegistrationStateStore.State state = new PublicRegistrationStateStore.State();
        state.tenant = TENANT;
        state.method = "password";
        state.purpose = "registration";
        state.processing = true;
        state.verifierVersion = com.github.sparkzxl.oauth.administration.principal.application.service.PublicAccountRequestVerifier.VERSION;
        state.verifierSalt = java.util.Base64.getEncoder().encodeToString(new byte[32]);
        state.requestVerifier = java.util.Base64.getEncoder().encodeToString(new byte[32]);
        state.expiresAt = System.currentTimeMillis() + 120000;
        when(stateStore.claimPasswordProcessing(eq("00000000-0000-0000-0000-000000000001"), eq(TENANT),
                eq(USERNAME), eq("registration"), eq("password"), anyList())).thenReturn(Optional.of(state));
        when(userRepository.getByTenantIdAndUsername(TENANT, USERNAME)).thenReturn(new User());

        ResponseEntity<Map<String, Object>> result = controller.complete(TENANT, passwordCompleteRequest(),
                new MockHttpServletRequest());

        assertThat(result.getBody()).containsEntry("status", "USERNAME_EXISTS")
                .containsEntry("message", "用户名已存在");
        verify(selfRegistrationUserService, never()).create(anyString(), anyString(), anyString(), anyBoolean(),
                anyString(), any(TenantLoginMethod.class), anyString());
    }

    /**
     * 验证租户策略缺失时公开策略失败关闭。
     */
    @Test
    void publicPoliciesFailClosedWhenTenantPolicyIsMissing() {
        activeTenant();
        when(policyRepository.findActiveByTenantId(TENANT)).thenReturn(Optional.empty());

        ResponseEntity<Map<String, Object>> registration = controller.policy(TENANT);
        ResponseEntity<PublicTenantAuthPolicyView> login = policyController.get(TENANT);

        assertThat(registration.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(registration.getBody())
                .containsEntry("enabled", false)
                .containsEntry("mode", "DISABLED");
        assertThat((Collection<?>) registration.getBody().get("methods")).isEmpty();
        assertThat(login.getBody().getRegistrationEnabled()).isFalse();
        assertThat(login.getBody().getPasswordResetEnabled()).isFalse();
        assertThat(login.getBody().getRememberMeEnabled()).isFalse();
        assertThat(login.getBody().getEnabledLoginMethods()).isEmpty();
        assertThat(registration.getHeaders().getCacheControl()).isEqualTo("no-store");
        assertThat(login.getHeaders().getCacheControl()).isEqualTo("no-store");
    }

    /**
     * 验证邀请制不会暴露为可注册，也无法启动注册。
     */
    @Test
    void inviteOnlyIsNotExposedAsEnabledAndCannotStartRegistration() {
        activeTenant();
        TenantLoginPolicy policy = policy("INVITE_ONLY", "email", null);
        when(policyRepository.findActiveByTenantId(TENANT)).thenReturn(Optional.of(policy));

        ResponseEntity<Map<String, Object>> registration = controller.policy(TENANT);
        PublicRegistrationStartDTO request = new PublicRegistrationStartDTO();
        request.setMethod("email");
        ResponseEntity<Map<String, Object>> start = controller.start(TENANT, request,
                new MockHttpServletRequest());

        assertThat(registration.getBody()).containsEntry("enabled", false).containsEntry("mode", "INVITE_ONLY");
        assertThat(start.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        verify(stateStore, never()).create(anyString(), anyString(), anyString());
    }

    /**
     * 验证自服务邮箱注册创建启用用户且不泄露凭证副作用。
     */
    @Test
    void selfServiceEmailRegistrationCreatesActiveTenantUserWithoutCredentialSideEffects() {
        activeTenant();
        when(policyRepository.findActiveByTenantId(TENANT))
                .thenReturn(Optional.of(policy("SELF_SERVICE", " EMAIL ,", null)));
        allowAccountAction("registration-complete", EMAIL, 10);
        PublicRegistrationStateStore.State state = new PublicRegistrationStateStore.State();
        state.tenant = TENANT;
        state.method = "email";
        state.purpose = "registration";
        state.verifierVersion = com.github.sparkzxl.oauth.administration.principal.application.service.PublicAccountRequestVerifier.VERSION;
        state.verifierSalt = java.util.Base64.getEncoder().encodeToString(new byte[32]);
        state.requestVerifier = state.verifierSalt;
        state.expiresAt = System.currentTimeMillis() + 120000;
        when(stateStore.claimProcessing(eq("00000000-0000-0000-0000-000000000001"), eq(TENANT), eq(EMAIL), eq("123456"), eq("registration"), eq("email"), any())).thenReturn(Optional.of(state));
        when(userRepository.getByTenantIdAndUsername(TENANT, EMAIL)).thenReturn(null);
        stubCreatedUser();

        ResponseEntity<Map<String, Object>> result = controller.complete(TENANT, completeRequest(), new MockHttpServletRequest());

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(result.getBody()).containsEntry("status", "ACTIVE").containsEntry("nextAction", "LOGIN");
        assertThat(result.getBody()).doesNotContainKeys("token", "accessToken", "authorizationCode", "redirectUrl", "subject");
        assertThat(result.getHeaders().getCacheControl()).isEqualTo("no-store");
        verify(selfRegistrationUserService).create(TENANT, EMAIL, strongPassword(), true, "2026-01",
                TenantLoginMethod.EMAIL, "master");
        verify(resetSecurityService, never()).revokeTenantCredentials(anyString(), any(User.class));
    }

    /** 数据库已完成时不按账号已存在拒绝，也不得再次进入创建回调。 */
    @Test
    void committedRegistrationRetryReturnsStoredResultWithoutReadingOrCreatingUser() {
        activeTenant();
        when(policyRepository.findActiveByTenantId(TENANT))
                .thenReturn(Optional.of(policy("SELF_SERVICE", "email", null)));
        allowAccountAction("registration-complete", EMAIL, 10);
        PublicRegistrationStateStore.State state = new PublicRegistrationStateStore.State();
        state.verifierVersion = com.github.sparkzxl.oauth.administration.principal.application.service.PublicAccountRequestVerifier.VERSION;
        state.verifierSalt = java.util.Base64.getEncoder().encodeToString(new byte[32]);
        state.requestVerifier = state.verifierSalt;
        state.expiresAt = System.currentTimeMillis() + 120000;
        when(stateStore.claimProcessing(eq("00000000-0000-0000-0000-000000000001"), eq(TENANT), eq(EMAIL),
                eq("123456"), eq("registration"), eq("email"), any())).thenReturn(Optional.of(state));
        org.mockito.Mockito.doReturn(Optional.of(new PublicAccountOperationResult("ACTIVE", 7L)))
                .when(operations).completed(TENANT, "registration",
                        "00000000-0000-0000-0000-000000000001");
        ResponseEntity<Map<String, Object>> result = controller.complete(TENANT, completeRequest(), new MockHttpServletRequest());
        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(result.getBody()).containsEntry("status", "ACTIVE").containsEntry("nextAction", "LOGIN");
        verifyNoInteractions(userRepository);
        verify(selfRegistrationUserService, never()).create(anyString(), anyString(), anyString(), anyBoolean(), anyString(),
                any(TenantLoginMethod.class), anyString());
    }

    /**
     * 缺少受保护流程时关闭旧纯密码旁路，不允许直接创建用户。
     */
    @Test
    void passwordRegistrationWithoutProtectedFlowIsRejected() {
        activeTenant();
        when(policyRepository.findActiveByTenantId(TENANT))
                .thenReturn(Optional.of(policy("SELF_SERVICE", "password", "email")));

        PublicRegistrationCompleteDTO request = completeRequest();
        request.setRegistrationId(null);
        request.setIdentifier("alice");
        request.setVerificationCode(null);
        ResponseEntity<Map<String, Object>> result = controller.complete(TENANT, request,
                new MockHttpServletRequest());

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        verifyNoInteractions(stateStore, delivery, selfRegistrationUserService, userRepository);
    }

    /**
     * 验证标识只去除首尾空白，大小写语义交给数据库排序规则。
     */
    @Test
    void registrationTrimsIdentifierButPreservesCaseForDatabaseCollation() {
        String identifier = "Alice@Example.Test";
        activeTenant();
        when(policyRepository.findActiveByTenantId(TENANT))
                .thenReturn(Optional.of(policy("SELF_SERVICE", "email", null)));
        allowAccountAction("registration-complete", identifier, 10);
        PublicRegistrationStateStore.State state = new PublicRegistrationStateStore.State();
        state.tenant = TENANT;
        state.method = "email";
        state.purpose = "registration";
        state.verifierVersion = com.github.sparkzxl.oauth.administration.principal.application.service.PublicAccountRequestVerifier.VERSION;
        state.verifierSalt = java.util.Base64.getEncoder().encodeToString(new byte[32]);
        state.requestVerifier = state.verifierSalt;
        state.expiresAt = System.currentTimeMillis() + 120000;
        when(stateStore.claimProcessing(eq("00000000-0000-0000-0000-000000000001"), eq(TENANT), eq(identifier), eq("123456"), eq("registration"), eq("email"), any())).thenReturn(Optional.of(state));
        when(userRepository.getByTenantIdAndUsername(TENANT, identifier)).thenReturn(null);
        stubCreatedUser();

        PublicRegistrationCompleteDTO request = completeRequest();
        request.setIdentifier("  " + identifier + "  ");
        ResponseEntity<Map<String, Object>> result = controller.complete(TENANT, request, new MockHttpServletRequest());

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        verify(selfRegistrationUserService).create(TENANT, identifier, strongPassword(), true, "2026-01",
                TenantLoginMethod.EMAIL, "master");
    }

    /**
     * 验证审批制注册创建禁用用户。
     */
    @Test
    void approvalRequiredRegistrationCreatesDisabledUser() {
        activeTenant();
        when(policyRepository.findActiveByTenantId(TENANT))
                .thenReturn(Optional.of(policy("APPROVAL_REQUIRED", "email", null)));
        allowAccountAction("registration-complete", EMAIL, 10);
        PublicRegistrationStateStore.State state = new PublicRegistrationStateStore.State();
        state.tenant = TENANT;
        state.method = "email";
        state.purpose = "registration";
        state.verifierVersion = com.github.sparkzxl.oauth.administration.principal.application.service.PublicAccountRequestVerifier.VERSION;
        state.verifierSalt = java.util.Base64.getEncoder().encodeToString(new byte[32]);
        state.requestVerifier = state.verifierSalt;
        state.expiresAt = System.currentTimeMillis() + 120000;
        when(stateStore.claimProcessing(eq("00000000-0000-0000-0000-000000000001"), eq(TENANT), eq(EMAIL), eq("123456"), eq("registration"), eq("email"), any())).thenReturn(Optional.of(state));
        when(userRepository.getByTenantIdAndUsername(TENANT, EMAIL)).thenReturn(null);
        stubCreatedUser();

        ResponseEntity<Map<String, Object>> result = controller.complete(TENANT, completeRequest(), new MockHttpServletRequest());

        assertThat(result.getBody()).containsEntry("status", "PENDING_APPROVAL")
                .containsEntry("nextAction", "WAIT_FOR_APPROVAL");
        verify(selfRegistrationUserService).create(TENANT, EMAIL, strongPassword(), false, "2026-01",
                TenantLoginMethod.EMAIL, "master");
    }

    /**
     * 验证策略中显式配置的用户类型覆盖租户默认值。
     */
    @Test
    void configuredRegistrationUserTypeOverridesTenantDefault() {
        activeTenant();
        when(policyRepository.findActiveByTenantId(TENANT))
                .thenReturn(Optional.of(policy("SELF_SERVICE", "email", null, "system")));
        allowAccountAction("registration-complete", EMAIL, 10);
        PublicRegistrationStateStore.State state = new PublicRegistrationStateStore.State();
        state.tenant = TENANT;
        state.method = "email";
        state.purpose = "registration";
        state.verifierVersion = com.github.sparkzxl.oauth.administration.principal.application.service.PublicAccountRequestVerifier.VERSION;
        state.verifierSalt = java.util.Base64.getEncoder().encodeToString(new byte[32]);
        state.requestVerifier = state.verifierSalt;
        state.expiresAt = System.currentTimeMillis() + 120000;
        when(stateStore.claimProcessing(eq("00000000-0000-0000-0000-000000000001"), eq(TENANT), eq(EMAIL), eq("123456"), eq("registration"), eq("email"), any())).thenReturn(Optional.of(state));
        when(userRepository.getByTenantIdAndUsername(TENANT, EMAIL)).thenReturn(null);
        stubCreatedUser();

        ResponseEntity<Map<String, Object>> result = controller.complete(TENANT, completeRequest(),
                new MockHttpServletRequest());

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        verify(selfRegistrationUserService).create(TENANT, EMAIL, strongPassword(), true, "2026-01",
                TenantLoginMethod.EMAIL, "system");
    }

    /**
     * 验证策略中白名单之外的用户类型失败关闭，不创建任何用户。
     */
    @Test
    void invalidRegistrationUserTypeFailsClosed() {
        activeTenant();
        when(policyRepository.findActiveByTenantId(TENANT))
                .thenReturn(Optional.of(policy("SELF_SERVICE", "email", null, "enterprise")));
        allowAccountAction("registration-complete", EMAIL, 10);
        ResponseEntity<Map<String, Object>> result = controller.complete(TENANT, completeRequest(),
                new MockHttpServletRequest());

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        verify(selfRegistrationUserService, never()).create(anyString(), anyString(), anyString(),
                anyBoolean(), anyString(), any(TenantLoginMethod.class), anyString());
    }

    /**
     * 验证策略关闭时密码重置失败关闭。
     */
    @Test
    void passwordResetFailsClosedWhenPolicyIsDisabled() {
        activeTenant();
        TenantLoginPolicy disabled = policy("SELF_SERVICE", "email", "phone");
        disabled.setPasswordResetEnabled(false);
        when(policyRepository.findActiveByTenantId(TENANT)).thenReturn(Optional.of(disabled));

        ResponseEntity<Map<String, Object>> result = controller.resetStart(TENANT, resetStartRequest(),
                new MockHttpServletRequest());

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(result.getHeaders().getCacheControl()).isEqualTo("no-store");
        verify(stateStore, never()).create(anyString(), anyString(), anyString(), anyString());
        verify(auditPublisher, never()).publish(anyString(), anyString(), anyString(), eq(true), any());
    }

    /**
     * 验证只允许手机验证时不会发送邮箱验证码。
     */
    @Test
    void passwordResetRejectsEmailDeliveryWhenOnlyPhoneMethodIsAllowed() {
        activeTenant();
        when(policyRepository.findActiveByTenantId(TENANT))
                .thenReturn(Optional.of(policy("SELF_SERVICE", "email", "phone")));

        ResponseEntity<Map<String, Object>> result = controller.resetStart(TENANT, resetStartRequest(),
                new MockHttpServletRequest());

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        verify(stateStore, never()).create(anyString(), anyString(), anyString(), anyString());
    }

    /**
     * 验证密码重置更新租户用户并撤销旧凭证且不自动登录。
     */
    @Test
    void verifiedPasswordResetUpdatesTenantUserAndRevokesCredentialsWithoutAutomaticLogin() {
        activeTenant();
        TenantLoginPolicy resetPolicy = policy("SELF_SERVICE", "email", "email");
        resetPolicy.setRevokeSessionsAfterReset(true);
        when(policyRepository.findActiveByTenantId(TENANT)).thenReturn(Optional.of(resetPolicy));
        allowAccountAction("reset-complete", EMAIL, 5);
        PublicRegistrationStateStore.State state = processingResetState();
        state.tenant = TENANT;
        state.method = "email";
        state.purpose = "password-reset";
        when(stateStore.claimProcessing(eq("f24b1a2e-1ca6-4e32-bf2d-2e1873172175"), eq(TENANT), eq(EMAIL), eq("123456"), eq("password-reset"), eq("email"), anyList())).thenReturn(Optional.of(state));
        state.subjectId = 123L;
        state.subjectVersion = 1;
        User user = new User().setId(123L).setUsername(EMAIL).setTenantId(TENANT)
                .setEmail("verified@example.test").setEmailVerified(true).setStatus(true).setVersion(1);
        when(userRepository.getActiveRecoverySubject(TENANT, 123L)).thenReturn(user);
        when(recoveryContacts.verifiedEmail(TENANT, 123L)).thenReturn(Optional.of("verified@example.test"));
        when(stateStore.matchesRecoveryChannel(state, "verified@example.test")).thenReturn(true);
        when(resetCommit.commit(any(), eq(123L), eq(1), eq(user.getEmail()), anyString()))
                .thenReturn(new PublicAccountOperationResult("PASSWORD_RESET", 123L));

        PublicPasswordResetCompleteDTO request = new PublicPasswordResetCompleteDTO();
        request.setResetId("f24b1a2e-1ca6-4e32-bf2d-2e1873172175");
        request.setIdentifier(EMAIL);
        request.setVerificationCode("123456");
        request.setPassword(strongPassword());
        ResponseEntity<Map<String, Object>> result = controller.resetComplete(TENANT, request, new MockHttpServletRequest());

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(result.getBody()).containsEntry("status", "PASSWORD_RESET_PENDING").containsEntry("nextAction", "WAIT_FOR_REVOCATION");
        assertThat(result.getBody()).doesNotContainKeys("token", "accessToken", "authorizationCode", "redirectUrl");
        verify(resetCommit).commit(any(), eq(123L), eq(1), eq(user.getEmail()), anyString());
        verify(userRepository, never()).getByTenantIdAndUsername(anyString(), anyString());
        verifyNoInteractions(resetSecurityService);
    }

    @Test
    void committedResetRetryDoesNotReadChangedUserOrWritePasswordAgain() {
        activeTenant();
        when(policyRepository.findActiveByTenantId(TENANT)).thenReturn(Optional.of(policy("SELF_SERVICE", "email", "email")));
        allowAccountAction("reset-complete", EMAIL, 5);
        PublicRegistrationStateStore.State state = processingResetState();
        state.subjectId = 123L;
        state.subjectVersion = 1;
        String id = "f24b1a2e-1ca6-4e32-bf2d-2e1873172175";
        when(stateStore.claimProcessing(eq(id), eq(TENANT), eq(EMAIL), eq("123456"), eq("password-reset"), eq("email"),
                eq(java.util.Arrays.asList(strongPassword(), "REVOKE_REQUIRED_V1")))).thenReturn(Optional.of(state));
        when(operations.completed(TENANT, "password-reset", id))
                .thenReturn(Optional.of(new PublicAccountOperationResult("PASSWORD_RESET", 123L)));
        assertThat(applicationService.resetComplete(TENANT, id, EMAIL, "123456", strongPassword(), "127.0.0.1").body())
                .containsEntry("status", "PASSWORD_RESET_PENDING").containsEntry("nextAction", "WAIT_FOR_REVOCATION");
        verifyNoInteractions(userRepository, recoveryContacts, resetCommit, resetSecurityService);
        verify(stateStore, never()).consumeVerified(any(), any(), any(), any(), any(), any());
    }

    @Test
    void resetPolicyCannotSkipRevocationOrConsumeProof() {
        activeTenant();
        TenantLoginPolicy policy = policy("SELF_SERVICE", "email", "email");
        policy.setRevokeSessionsAfterReset(false);
        when(policyRepository.findActiveByTenantId(TENANT)).thenReturn(Optional.of(policy));
        allowAccountAction("reset-complete", EMAIL, 5);
        assertThat(applicationService.resetComplete(TENANT, "reset-1", EMAIL, "123456", strongPassword(), "127.0.0.1")
                .status().name()).isEqualTo("INVALID");
        verifyNoInteractions(stateStore, userRepository, resetCommit, resetSecurityService);
    }

    /** 启动时未验证邮箱只能建立虚拟流程，不把账号 ID 放入可用恢复绑定。 */
    @Test
    void unverifiedEmailStartsDummyRecoveryFlow() {
        activeTenant();
        when(policyRepository.findActiveByTenantId(TENANT))
                .thenReturn(Optional.of(policy("SELF_SERVICE", "email", "email")));
        allowAccountAction("reset-start", EMAIL, 5);
        when(userRepository.getByTenantIdAndUsername(TENANT, EMAIL)).thenReturn(new User()
                .setId(123L).setTenantId(TENANT).setStatus(true).setVersion(1)
                .setEmail(EMAIL).setEmailVerified(false));
        when(stateStore.createReset(TENANT, EMAIL, null, null, null)).thenReturn("dummy-flow");

        assertThat(applicationService.resetStart(TENANT, EMAIL, "127.0.0.1").body())
                .containsEntry("resetId", "dummy-flow").doesNotContainKeys("subjectId", "email");

        verify(stateStore).createReset(TENANT, EMAIL, null, null, null);
        verifyNoInteractions(delivery, resetSecurityService);
    }

    /** 用户列有合法邮箱也不能绕过受控揭示；能力未就绪时只建虚拟流程。 */
    @Test
    void validUserColumnCannotReplaceUnavailableRecoveryContact() {
        activeTenant();
        when(policyRepository.findActiveByTenantId(TENANT))
                .thenReturn(Optional.of(policy("SELF_SERVICE", "email", "email")));
        allowAccountAction("reset-start", EMAIL, 5);
        when(userRepository.getByTenantIdAndUsername(TENANT, EMAIL)).thenReturn(new User()
                .setId(123L).setTenantId(TENANT).setStatus(true).setVersion(1)
                .setEmail(EMAIL).setEmailVerified(true));
        when(stateStore.createReset(TENANT, EMAIL, null, null, null)).thenReturn("dummy-flow");

        assertThat(applicationService.resetStart(TENANT, EMAIL, "127.0.0.1").body())
                .containsEntry("resetId", "dummy-flow");

        verify(recoveryContacts).verifiedEmail(TENANT, 123L);
        verify(stateStore).createReset(TENANT, EMAIL, null, null, null);
        verifyNoInteractions(delivery, resetSecurityService);
    }

    /** 已验证渠道在流程中变化时，持有码也不能改密。 */
    @Test
    void changedRecoveryChannelCannotResetPassword() {
        activeTenant();
        when(policyRepository.findActiveByTenantId(TENANT))
                .thenReturn(Optional.of(policy("SELF_SERVICE", "email", "email")));
        allowAccountAction("reset-complete", EMAIL, 5);
        PublicRegistrationStateStore.State state = processingResetState();
        state.subjectId = 123L;
        state.subjectVersion = 1;
        state.purpose = "password-reset";
        when(stateStore.claimProcessing(eq("f24b1a2e-1ca6-4e32-bf2d-2e1873172175"), eq(TENANT), eq(EMAIL), eq("123456"), eq("password-reset"), eq("email"), anyList()))
                .thenReturn(Optional.of(state));
        User user = new User().setId(123L).setTenantId(TENANT).setStatus(true).setVersion(1)
                .setEmail("changed@example.test").setEmailVerified(true);
        when(userRepository.getActiveRecoverySubject(TENANT, 123L)).thenReturn(user);
        when(recoveryContacts.verifiedEmail(TENANT, 123L)).thenReturn(Optional.of("changed@example.test"));

        assertThat(applicationService.resetComplete(TENANT, "f24b1a2e-1ca6-4e32-bf2d-2e1873172175", EMAIL, "123456",
                strongPassword(), "127.0.0.1").status().name()).isEqualTo("INVALID");

        verify(userRepository, never()).updateRecoveryPassword(any(), anyString());
        verifyNoInteractions(resetSecurityService);
    }

    /** 另一个流程已变更用户版本后，旧验证码不能拿新版本覆盖其结果。 */
    @Test
    void changedSubjectVersionInvalidatesOlderRecoveryFlow() {
        activeTenant();
        when(policyRepository.findActiveByTenantId(TENANT))
                .thenReturn(Optional.of(policy("SELF_SERVICE", "email", "email")));
        allowAccountAction("reset-complete", EMAIL, 5);
        PublicRegistrationStateStore.State state = processingResetState();
        state.subjectId = 123L;
        state.subjectVersion = 1;
        state.purpose = "password-reset";
        when(stateStore.claimProcessing(eq("f24b1a2e-1ca6-4e32-bf2d-2e1873172175"), eq(TENANT), eq(EMAIL), eq("123456"), eq("password-reset"), eq("email"), anyList()))
                .thenReturn(Optional.of(state));
        when(userRepository.getActiveRecoverySubject(TENANT, 123L)).thenReturn(new User()
                .setId(123L).setTenantId(TENANT).setStatus(true).setVersion(2)
                .setEmail("verified@example.test").setEmailVerified(true));

        assertThat(applicationService.resetComplete(TENANT, "f24b1a2e-1ca6-4e32-bf2d-2e1873172175", EMAIL, "123456",
                strongPassword(), "127.0.0.1").status().name()).isEqualTo("INVALID");

        verify(userRepository, never()).updateRecoveryPassword(any(), anyString());
        verifyNoInteractions(recoveryContacts, resetSecurityService);
    }

    /** 数据库乐观条件未匹配不能返回成功，也不能撤销另一次更新后的凭证。 */
    @Test
    void staleRecoveryUpdateFailsWithoutRevocation() {
        activeTenant();
        TenantLoginPolicy resetPolicy = policy("SELF_SERVICE", "email", "email");
        resetPolicy.setRevokeSessionsAfterReset(true);
        when(policyRepository.findActiveByTenantId(TENANT)).thenReturn(Optional.of(resetPolicy));
        allowAccountAction("reset-complete", EMAIL, 5);
        PublicRegistrationStateStore.State state = processingResetState();
        state.subjectId = 123L;
        state.subjectVersion = 1;
        state.purpose = "password-reset";
        when(stateStore.claimProcessing(eq("f24b1a2e-1ca6-4e32-bf2d-2e1873172175"), eq(TENANT), eq(EMAIL), eq("123456"), eq("password-reset"), eq("email"), anyList()))
                .thenReturn(Optional.of(state));
        User user = new User().setId(123L).setTenantId(TENANT).setStatus(true).setVersion(1)
                .setEmail("verified@example.test").setEmailVerified(true);
        when(userRepository.getActiveRecoverySubject(TENANT, 123L)).thenReturn(user);
        when(recoveryContacts.verifiedEmail(TENANT, 123L)).thenReturn(Optional.of("verified@example.test"));
        when(stateStore.matchesRecoveryChannel(state, "verified@example.test")).thenReturn(true);
        when(resetCommit.commit(any(), eq(123L), eq(1), anyString(), anyString()))
                .thenThrow(new IllegalStateException("simulated stale update"));

        assertThat(applicationService.resetComplete(TENANT, "f24b1a2e-1ca6-4e32-bf2d-2e1873172175", EMAIL, "123456",
                strongPassword(), "127.0.0.1").status().name()).isEqualTo("INVALID");

        verify(resetCommit).commit(any(), eq(123L), eq(1), eq(user.getEmail()), anyString());
        verifyNoInteractions(resetSecurityService);
    }

    /** 未绑定主体的旧重置流程不能按调用者邮箱重新选择用户。 */
    @Test
    void legacyResetWithoutSubjectCannotChooseAccountAtCompletion() {
        activeTenant();
        when(policyRepository.findActiveByTenantId(TENANT))
                .thenReturn(Optional.of(policy("SELF_SERVICE", "email", "email")));
        allowAccountAction("reset-complete", EMAIL, 5);
        PublicRegistrationStateStore.State state = processingResetState();
        state.purpose = "password-reset";
        when(stateStore.claimProcessing(eq("f24b1a2e-1ca6-4e32-bf2d-2e1873172175"), eq(TENANT), eq(EMAIL), eq("123456"), eq("password-reset"), eq("email"), anyList()))
                .thenReturn(Optional.of(state));

        applicationService.resetComplete(TENANT, "f24b1a2e-1ca6-4e32-bf2d-2e1873172175", EMAIL, "123456", strongPassword(), "127.0.0.1");

        verifyNoInteractions(userRepository, resetSecurityService);
    }

    /** 发码只向启动时绑定的已验证渠道投递，不向调用者账号字段投递。 */
    @Test
    void resetCodeUsesBoundVerifiedRecoveryChannel() {
        activeTenant();
        when(policyRepository.findActiveByTenantId(TENANT))
                .thenReturn(Optional.of(policy("SELF_SERVICE", "email", "email")));
        allowAccountAction("reset-code", EMAIL, 3);
        when(challengeVerifier.verify(anyString(), anyString(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn(true);
        PublicRegistrationStateStore.State state = new PublicRegistrationStateStore.State();
        state.subjectId = 123L;
        state.subjectVersion = 1;
        User user = new User().setId(123L).setTenantId(TENANT).setStatus(true).setVersion(1)
                .setEmail("verified@example.test").setEmailVerified(true);
        when(stateStore.resetState("f24b1a2e-1ca6-4e32-bf2d-2e1873172175", TENANT, EMAIL)).thenReturn(Optional.of(state));
        when(userRepository.getActiveRecoverySubject(TENANT, 123L)).thenReturn(user);
        when(recoveryContacts.verifiedEmail(TENANT, 123L)).thenReturn(Optional.of("verified@example.test"));
        when(stateStore.matchesRecoveryChannel(state, "verified@example.test")).thenReturn(true);
        when(stateStore.issueCode("f24b1a2e-1ca6-4e32-bf2d-2e1873172175", TENANT, EMAIL, "password-reset", "email"))
                .thenReturn(Optional.of("test-only-code"));

        applicationService.resetCode(TENANT, "f24b1a2e-1ca6-4e32-bf2d-2e1873172175", EMAIL, "test-challenge", "127.0.0.1");

        verify(delivery).deliver(TENANT, "email", "verified@example.test", "test-only-code");
        verify(userRepository, never()).getByTenantIdAndUsername(anyString(), anyString());
        verify(stateStore, never()).invalidate(anyString());
    }

    /**
     * 验证租户禁用后先拒绝请求再查询策略。
     */
    @Test
    void disabledTenantIsRejectedBeforePolicyLookup() {
        when(tenantInfoRepository.getByTenantId(TENANT)).thenReturn(null);

        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> controller.policy(TENANT));
        verify(policyRepository, never()).findActiveByTenantId(anyString());
    }

    /**
     * 打桩自助注册用户创建结果。
     */
    private void stubCreatedUser() {
        when(selfRegistrationUserService.create(anyString(), anyString(), anyString(), anyBoolean(), anyString(),
                any(TenantLoginMethod.class), anyString()))
                .thenAnswer(invocation -> Optional.of(new User().setId(7L)
                        .setUsername(invocation.getArgument(1))
                        .setStatus(invocation.getArgument(3))));
    }

    /**
     * 放行标识与来源地址双层限流。
     *
     * @param action          动作标识
     * @param identifier      账号标识
     * @param identifierLimit 标识维度限制
     */
    private void allowAccountAction(String action, String identifier, int identifierLimit) {
        when(rateLimiter.allow(eq(TENANT), eq(action), eq(identifier), eq("127.0.0.1"), eq(identifierLimit),
                any(Duration.class)))
                .thenReturn(true);
        when(rateLimiter.allow(eq(TENANT), eq(action + ":source"), isNull(), eq("127.0.0.1"),
                eq(identifierLimit * 5), any(Duration.class))).thenReturn(true);
    }

    /**
     * 构造符合租户密码策略的强密码。
     *
     * @return 强密码
     */
    private String strongPassword() {
        return "StrongPassword123";
    }

    /**
     * 构造独立注册完成请求。
     *
     * @return 独立注册完成请求
     */
    private PublicRegistrationCompleteDTO completeRequest() {
        PublicRegistrationCompleteDTO request = new PublicRegistrationCompleteDTO();
        request.setRegistrationId("00000000-0000-0000-0000-000000000001");
        request.setIdentifier(EMAIL);
        request.setVerificationCode("123456");
        request.setPassword(strongPassword());
        request.setTermsVersion("2026-01");
        request.setTermsAccepted("true");
        return request;
    }

    /**
     * 构造纯密码注册完成请求。
     *
     * @return 无验证码的密码注册请求
     */
    private PublicRegistrationCompleteDTO passwordCompleteRequest() {
        PublicRegistrationCompleteDTO request = new PublicRegistrationCompleteDTO();
        request.setRegistrationId("00000000-0000-0000-0000-000000000001");
        request.setIdentifier(USERNAME);
        request.setPassword(strongPassword());
        request.setTermsVersion("2026-01");
        request.setTermsAccepted("true");
        return request;
    }

    /**
     * 构造密码重置启动请求。
     *
     * @return 密码重置启动请求
     */
    private PublicPasswordResetStartDTO resetStartRequest() {
        PublicPasswordResetStartDTO request = new PublicPasswordResetStartDTO();
        request.setIdentifier(EMAIL);
        return request;
    }

    private static TenantLoginPolicy policy(String mode, String registrationMethods, String resetMethods) {
        return policy(mode, registrationMethods, resetMethods, null);
    }

    /**
     * 构造带公开注册用户类型的租户策略。
     *
     * @param mode                 注册模式
     * @param registrationMethods  注册方式
     * @param resetMethods         密码重置验证方式
     * @param registrationUserType 公开注册用户类型
     * @return 租户策略
     */
    private static TenantLoginPolicy policy(String mode, String registrationMethods, String resetMethods,
                                            String registrationUserType) {
        TenantLoginPolicy policy = new TenantLoginPolicy();
        policy.setRegistrationMode(mode);
        policy.setRegistrationMethods(registrationMethods);
        policy.setRegistrationUserType(registrationUserType);
        policy.setAllowedLoginMethods("password,email");
        policy.setPasswordResetEnabled(resetMethods != null);
        policy.setPasswordResetMethods(resetMethods);
        policy.setRememberMeEnabled(false);
        policy.setRememberMeMaxAgeSeconds(0);
        policy.setRevokeSessionsAfterReset(true);
        policy.setStatus(true);
        return policy;
    }

    private static PublicRegistrationStateStore.State processingResetState() {
        PublicRegistrationStateStore.State state = new PublicRegistrationStateStore.State();
        state.verifierVersion = com.github.sparkzxl.oauth.administration.principal.application.service.PublicAccountRequestVerifier.VERSION;
        state.verifierSalt = java.util.Base64.getEncoder().encodeToString(new byte[32]);
        state.requestVerifier = java.util.Base64.getEncoder().encodeToString(new byte[32]);
        state.expiresAt = System.currentTimeMillis() + 120000;
        return state;
    }

    private void activeTenant() {
        TenantInfo info = new TenantInfo();
        info.setStatus(true);
        when(tenantInfoRepository.getByTenantId(TENANT)).thenReturn(info);
    }
}
