package org.apollo.oauth.administration.principal.interfaces.http;

import org.apollo.oauth.administration.shared.infrastructure.config.ApolloDeploymentProperties;
import java.time.Duration;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import org.apollo.oauth.administration.principal.application.service.PasswordResetSecurityService;
import org.apollo.oauth.administration.principal.application.service.PublicAccountRequestRateLimiter;
import org.apollo.oauth.administration.principal.application.service.PublicRegistrationApplicationService;
import org.apollo.oauth.administration.principal.application.service.PublicRegistrationAuditPublisher;
import org.apollo.oauth.administration.principal.application.service.PublicRegistrationStateStore;
import org.apollo.oauth.administration.principal.application.service.PublicRegistrationVerificationDelivery;
import org.apollo.oauth.administration.principal.application.service.PublicSelfRegistrationUserService;
import org.apollo.oauth.administration.principal.domain.repository.UserRepository;
import org.apollo.oauth.administration.principal.infrastructure.adapter.PublicAccountClientAddressResolver;
import org.apollo.oauth.administration.principal.infrastructure.config.PublicAccountClientAddressProperties;
import org.apollo.oauth.administration.principal.infrastructure.entity.User;
import org.apollo.oauth.administration.principal.application.model.PublicPasswordResetCompleteDTO;
import org.apollo.oauth.administration.principal.application.model.PublicPasswordResetStartDTO;
import org.apollo.oauth.administration.principal.application.model.PublicRegistrationCompleteDTO;
import org.apollo.oauth.administration.principal.application.model.PublicRegistrationStartDTO;
import org.apollo.oauth.administration.authentication.application.model.PublicTenantAuthPolicyView;
import org.apollo.oauth.administration.platform.application.service.PersistentSessionCeilingService;
import org.apollo.oauth.administration.authentication.application.service.TenantAuthPageAppearanceResolver;
import org.apollo.oauth.administration.authentication.application.service.TenantAuthPolicyApplicationService;
import org.apollo.oauth.administration.principal.domain.repository.TenantInfoRepository;
import org.apollo.oauth.administration.authentication.domain.repository.TenantLoginPolicyRepository;
import org.apollo.oauth.administration.principal.infrastructure.entity.TenantInfo;
import org.apollo.oauth.administration.authentication.infrastructure.entity.TenantLoginPolicy;
import org.apollo.oauth.administration.authentication.interfaces.PublicTenantAuthPolicyController;
import org.apollo.oauth.administration.shared.contract.application.TenantLoginMethod;
import org.apollo.oauth.administration.shared.infrastructure.security.RequestLocalContextScope;
import org.apollo.oauth.administration.support.TenantAuthPolicyTestSupport;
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

    private PublicRegistrationController controller;
    private PublicTenantAuthPolicyController policyController;

    /**
     * 构建聚合应用服务与薄 HTTP 接口，保持业务行为在应用层测试。
     */
    @BeforeEach
    void setUp() {
        PublicRegistrationApplicationService applicationService = new PublicRegistrationApplicationService(
                TenantAuthPolicyTestSupport.projectionProvider(tenantInfoRepository, policyRepository),
                userRepository, stateStore, delivery, auditPublisher, resetSecurityService, rateLimiter,
                selfRegistrationUserService);
        controller = new PublicRegistrationController(applicationService,
                new PublicAccountClientAddressResolver(new PublicAccountClientAddressProperties()),
                new RequestLocalContextScope());
        ApolloDeploymentProperties ssoProperties = new ApolloDeploymentProperties();
        ssoProperties.getSso().getHardLimits().setMaxLifetimeCeiling(Duration.ofHours(24));
        policyController = new PublicTenantAuthPolicyController(new TenantAuthPolicyApplicationService(
                TenantAuthPolicyTestSupport.projectionProvider(tenantInfoRepository, policyRepository),
                new PersistentSessionCeilingService(ssoProperties), appearanceResolver));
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
        when(stateStore.consumeVerified("reg-1", TENANT, EMAIL, "123456")).thenReturn(Optional.of(state));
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

    /**
     * 验证账号密码直接注册不依赖邮箱验证码和 SMTP 状态。
     */
    @Test
    void selfServicePasswordRegistrationCreatesUserWithoutEmailVerificationState() {
        activeTenant();
        when(policyRepository.findActiveByTenantId(TENANT))
                .thenReturn(Optional.of(policy("SELF_SERVICE", "password", "email")));
        allowAccountAction("registration-complete", "alice", 10);
        when(userRepository.getByTenantIdAndUsername(TENANT, "alice")).thenReturn(null);
        stubCreatedUser();

        PublicRegistrationCompleteDTO request = completeRequest();
        request.setRegistrationId(null);
        request.setIdentifier("alice");
        request.setVerificationCode(null);
        ResponseEntity<Map<String, Object>> result = controller.complete(TENANT, request,
                new MockHttpServletRequest());

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(result.getBody()).containsEntry("status", "ACTIVE").containsEntry("nextAction", "LOGIN");
        verify(selfRegistrationUserService).create(TENANT, "alice", strongPassword(), true, "2026-01",
                TenantLoginMethod.PASSWORD, "master");
        verifyNoInteractions(stateStore, delivery);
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
        when(stateStore.consumeVerified("reg-1", TENANT, identifier, "123456")).thenReturn(Optional.of(state));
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
        when(stateStore.consumeVerified("reg-1", TENANT, EMAIL, "123456")).thenReturn(Optional.of(state));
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
        when(stateStore.consumeVerified("reg-1", TENANT, EMAIL, "123456")).thenReturn(Optional.of(state));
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
        PublicRegistrationStateStore.State state = new PublicRegistrationStateStore.State();
        state.tenant = TENANT;
        state.method = "email";
        state.purpose = "registration";
        when(stateStore.consumeVerified("reg-1", TENANT, EMAIL, "123456")).thenReturn(Optional.of(state));
        when(userRepository.getByTenantIdAndUsername(TENANT, EMAIL)).thenReturn(null);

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
        PublicRegistrationStateStore.State state = new PublicRegistrationStateStore.State();
        state.tenant = TENANT;
        state.method = "email";
        state.purpose = "password-reset";
        when(stateStore.consumeVerified("reset-1", TENANT, EMAIL, "123456")).thenReturn(Optional.of(state));
        User user = new User().setId(123L).setUsername(EMAIL).setTenantId(TENANT);
        when(userRepository.getByTenantIdAndUsername(TENANT, EMAIL)).thenReturn(user);

        PublicPasswordResetCompleteDTO request = new PublicPasswordResetCompleteDTO();
        request.setResetId("reset-1");
        request.setIdentifier(EMAIL);
        request.setVerificationCode("123456");
        request.setPassword(strongPassword());
        ResponseEntity<Map<String, Object>> result = controller.resetComplete(TENANT, request, new MockHttpServletRequest());

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(result.getBody()).containsEntry("nextAction", "LOGIN");
        assertThat(result.getBody()).doesNotContainKeys("token", "accessToken", "authorizationCode", "redirectUrl");
        verify(userRepository).updateById(any(User.class));
        verify(resetSecurityService).revokeTenantCredentials(TENANT, user);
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
                .thenAnswer(invocation -> Optional.of(new User()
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
        request.setRegistrationId("reg-1");
        request.setIdentifier(EMAIL);
        request.setVerificationCode("123456");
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
        policy.setRevokeSessionsAfterReset(false);
        policy.setStatus(true);
        return policy;
    }

    private void activeTenant() {
        TenantInfo info = new TenantInfo();
        info.setStatus(true);
        when(tenantInfoRepository.getByTenantId(TENANT)).thenReturn(info);
    }
}
