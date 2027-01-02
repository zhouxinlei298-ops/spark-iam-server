package com.github.sparkzxl.oauth.iam.authorization.application.service;

import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.iam.authentication.AuthenticationBeginRequest;
import com.github.sparkzxl.iam.authentication.AuthenticationChallenge;
import com.github.sparkzxl.iam.authentication.AuthenticationCommand;
import com.github.sparkzxl.iam.authentication.AuthenticationInteractionMode;
import com.github.sparkzxl.iam.authentication.AuthenticationMethod;
import com.github.sparkzxl.iam.authentication.AuthenticationMethodDescriptor;
import com.github.sparkzxl.iam.authentication.AuthenticationMethodHandler;
import com.github.sparkzxl.iam.authentication.AuthenticationMethodRegistry;
import com.github.sparkzxl.iam.authentication.AuthenticationRequest;
import com.github.sparkzxl.iam.authentication.AuthenticationResult;
import com.github.sparkzxl.iam.authentication.TrustedInteractionAttributes;
import com.github.sparkzxl.iam.authentication.VerificationEvidence;
import com.github.sparkzxl.iam.authentication.VerificationMethod;
import com.github.sparkzxl.iam.authentication.VerificationMethodDescriptor;
import com.github.sparkzxl.iam.authentication.VerificationMethodHandler;
import com.github.sparkzxl.iam.authentication.VerificationMethodRegistry;
import com.github.sparkzxl.iam.authentication.VerificationRequest;
import com.github.sparkzxl.iam.authentication.VerificationResult;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;
import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;
import com.github.sparkzxl.iam.core.response.IamResponse;
import com.github.sparkzxl.iam.core.response.contract.IamResponsePolicies;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.server.authorization.AuthorizationEndpointRequest;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.client.RegisteredClientRepository;
import com.github.sparkzxl.iam.server.error.AuthorizationServerException;
import com.github.sparkzxl.iam.server.interaction.AuthorizationInteractionOutcome;
import com.github.sparkzxl.iam.server.interaction.AuthorizationInteractionRequest;
import com.github.sparkzxl.iam.server.interaction.AuthorizationInteractionResume;
import com.github.sparkzxl.iam.server.routing.AuthorizationEndpointRoute;
import com.github.sparkzxl.iam.server.routing.AuthorizationEndpointRouteBuilder;
import com.github.sparkzxl.iam.server.token.InMemoryAuthorizationService;
import com.github.sparkzxl.iam.server.user.UserIdentityNotFoundException;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationEndpointRenderers;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationErrorRenderer;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionContext;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionOrchestrator;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionStep;
import com.github.sparkzxl.iam.spring.web.server.interaction.InMemoryAuthorizationInteractionStore;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.shared.contract.scope.ScopePolicyQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.application.LoginPolicySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredClientSnapshotQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantLoginPolicyQuery;
import com.github.sparkzxl.oauth.iam.authorization.application.VerificationMethodResolver;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.SparkUserDetailsService;
import com.github.sparkzxl.oauth.iam.authorization.application.exception.AuthorizationInteractionException;
import com.github.sparkzxl.oauth.iam.authorization.application.service.InteractionTotpEnrollmentStore;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.AuthorizationInteractionResumeResult;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.InteractionTotpEnrollment;
import com.github.sparkzxl.oauth.iam.authorization.application.model.AuthorizationInteractionDenyDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.AuthorizationInteractionResumeDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.typed.AuthenticationBeginCommandDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.typed.OtpVerificationProofDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.typed.VerificationBeginCommandDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.typed.VerificationCompleteCommandDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.AuthorizationTotpEnrollmentVO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.LoginInteractionVO;
import com.github.sparkzxl.oauth.iam.shared.context.SparkOauthContextBinder;
import com.github.sparkzxl.oauth.sharedkernel.application.ApplicationId;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 授权交互服务实现测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
class AuthorizationInteractionServiceImplTest {

    private final InMemoryAuthorizationInteractionStore interactionStore = new InMemoryAuthorizationInteractionStore();

    @Mock
    private RegisteredClientRepository registeredClientRepository;
    @Mock
    private RegisteredClientSnapshotQuery registeredClientSnapshotQuery;
    @Mock
    private TenantLoginPolicyQuery applicationLoginPolicyQuery;
    @Mock
    private ScopePolicyQuery scopePolicyQuery;
    @Mock
    private SparkUserDetailsService userDetailsService;
    private RecordingAuthenticationHandler passkeyHandler;
    private AuthenticationMethodRegistry authenticationMethodRegistry;
    private VerificationMethodRegistry verificationMethodRegistry;
    /**
     * 交互内一次性 TOTP 绑定材料存储（默认无材料，需要时按用例打桩）。
     */
    private final InteractionTotpEnrollmentStore totpEnrollmentStore =
            org.mockito.Mockito.mock(InteractionTotpEnrollmentStore.class);

    private AuthorizationInteractionServiceImpl service;

    @BeforeEach
    void setUp() {
        RequestLocalContextHolder.remove();
        AuthorizationEndpointRoute route = new AuthorizationEndpointRouteBuilder()
                .clientRepository(registeredClientRepository)
                .authorizationService(new InMemoryAuthorizationService())
                .build();
        AuthorizationInteractionOrchestrator orchestrator = new AuthorizationInteractionOrchestrator(
                interactionStore, null, new AuthorizationEndpointRenderers(null, null,
                new AuthorizationErrorRenderer(IamResponsePolicies.standard())),
                null, route);
        passkeyHandler = new RecordingAuthenticationHandler();
        authenticationMethodRegistry = new AuthenticationMethodRegistry(Collections.singletonList(passkeyHandler));
        verificationMethodRegistry = new VerificationMethodRegistry(Collections.emptyList());
        service = new AuthorizationInteractionServiceImpl(interactionStore, totpEnrollmentStore,
                applicationLoginPolicyQuery, registeredClientRepository, userDetailsService, orchestrator, null,
                registeredClientSnapshotQuery, scopePolicyQuery, authenticationMethodRegistry,
                methodResolver(verificationMethodRegistry), (tenantId, appId) -> Optional.empty());
    }

    @Test
    void scopeMetadataFailureFallsBackToEmptyDisplayCatalogOnly() {
        when(scopePolicyQuery.listByScopeCodes(Collections.singleton("profile")))
                .thenThrow(new IllegalStateException("metadata unavailable"));
        java.util.Map<?, ?> catalog = org.springframework.test.util.ReflectionTestUtils.invokeMethod(
                service, "resolveScopeCatalog", Collections.singleton("profile"));
        org.assertj.core.api.Assertions.assertThat(catalog).isEmpty();
    }

    @Test
    void scopeDisplayCatalogPreservesMetadataAndOmitsUnknownScopes() {
        com.github.sparkzxl.oauth.administration.shared.contract.scope.ScopePolicySnapshot snapshot =
                com.github.sparkzxl.oauth.administration.shared.contract.scope.ScopePolicySnapshot.builder()
                        .scopeCode("profile").scopeName("Profile").description("User profile").build();
        when(scopePolicyQuery.listByScopeCodes(java.util.Arrays.asList("profile", "missing")))
                .thenReturn(Collections.singletonList(snapshot));
        java.util.Map<String, com.github.sparkzxl.oauth.administration.shared.contract.scope.ScopePolicySnapshot> catalog =
                org.springframework.test.util.ReflectionTestUtils.invokeMethod(service, "resolveScopeCatalog",
                        java.util.Arrays.asList("profile", "missing"));
        org.assertj.core.api.Assertions.assertThat(catalog).containsEntry("profile", snapshot).doesNotContainKey("missing");
    }

    @Test
    void resumeConsentStepUsesTheStoredIdentityWithoutReloadingTheSubject() {
        saveConsentInteraction("interaction-consent", "csrf-consent", authenticatedIdentity("42"));
        when(registeredClientRepository.findByClientId("master")).thenReturn(registeredClient());
        AuthorizationInteractionResumeDTO request = resumeRequest("interaction-consent", "csrf-consent");
        request.setConsent(Boolean.TRUE);

        AuthorizationInteractionResumeResult result = service.resume(request);

        assertEquals(302, result.response().status());
        assertTrue(result.response().headers().get("Location").startsWith(
                "https://client.example.com/callback?code="));
        verify(applicationLoginPolicyQuery, never()).findByApplicationId(any(ApplicationId.class));
    }

    @Test
    void denyConsentStepRedirectsStandardAccessDeniedAndConsumesInteraction() {
        saveConsentInteraction("interaction-deny", "csrf-deny", authenticatedIdentity("42"));
        AuthorizationInteractionDenyDTO request = new AuthorizationInteractionDenyDTO();
        request.setInteractionId("interaction-deny");
        request.setCsrfToken("csrf-deny");

        IamResponse response = service.deny(request);

        assertEquals(302, response.status());
        assertTrue(response.headers().get("Location").contains("error=access_denied"));
        assertTrue(response.headers().get("Location").contains("state=state"));
        assertEquals(Optional.empty(), interactionStore.findById("interaction-deny"));
    }

    @Test
    void verificationCommandRejectsAMethodThatCannotPerformAdditionalVerification() {
        saveFlowVerificationInteraction("interaction-verification", "csrf-verification");
        AuthorizationInteractionResumeDTO request = resumeRequest("interaction-verification",
                "csrf-verification");
        VerificationCompleteCommandDTO command = new VerificationCompleteCommandDTO();
        command.setType("verification.complete");
        command.setMethod("PASSWORD");
        OtpVerificationProofDTO proof = new OtpVerificationProofDTO();
        proof.setKind("otp");
        proof.setValue("123456");
        command.setProof(proof);
        request.setCommand(command);

        assertThrows(AuthorizationInteractionException.class, () -> service.resume(request));
    }

    @Test
    void authenticationBeginOnlyDispatchesPasskeyFromALoginInteraction() {
        saveFlowLoginInteraction("interaction-begin", "csrf-begin");
        AuthenticationBeginCommandDTO command = new AuthenticationBeginCommandDTO();
        command.setType("authentication.begin");
        command.setMethod("PASSKEY");
        AuthorizationInteractionResumeDTO request = resumeRequest("interaction-begin", "csrf-begin");
        request.setCommand(command);
        when(registeredClientRepository.findByClientId("master")).thenReturn(registeredClient());
        when(applicationLoginPolicyQuery.findByApplicationId(ApplicationId.of("master")))
                .thenReturn(Optional.of(loginPolicy()));

        AuthorizationInteractionResumeResult result = service.resume(request);

        assertTrue(result.authenticationChallenge());
        assertEquals("challenge-1", ((Map<?, ?>) result.response().body()).get("challengeId"));
        assertEquals("no-store", result.response().headers().get("Cache-Control"));
        assertEquals(1, passkeyHandler.beginCount);
    }

    @Test
    void authenticationBeginRejectsPasskeyWhenTheLoginPolicyDoesNotEnableIt() {
        saveFlowLoginInteraction("interaction-begin-disabled", "csrf-begin-disabled");
        AuthenticationBeginCommandDTO command = new AuthenticationBeginCommandDTO();
        command.setType("authentication.begin");
        command.setMethod("PASSKEY");
        AuthorizationInteractionResumeDTO request = resumeRequest("interaction-begin-disabled",
                "csrf-begin-disabled");
        request.setCommand(command);
        when(applicationLoginPolicyQuery.findByApplicationId(ApplicationId.of("master")))
                .thenReturn(Optional.of(loginPolicy("password")));

        assertThrows(AuthorizationInteractionException.class, () -> service.resume(request));
        assertEquals(0, passkeyHandler.beginCount);
    }

    @Test
    void authenticationBeginRejectsNonLoginInteraction() {
        saveFlowVerificationInteraction("interaction-begin-invalid", "csrf-begin-invalid");
        AuthenticationBeginCommandDTO command = new AuthenticationBeginCommandDTO();
        command.setType("authentication.begin");
        command.setMethod("PASSKEY");
        AuthorizationInteractionResumeDTO request =
                resumeRequest("interaction-begin-invalid", "csrf-begin-invalid");
        request.setCommand(command);

        assertThrows(AuthorizationInteractionException.class, () -> service.resume(request));
        assertEquals(0, passkeyHandler.beginCount);
    }

    /**
     * begin 只服务挑战-响应式方法：密码是直接证明，即使策略启用也不能取挑战。
     */
    @Test
    void authenticationBeginRejectsDirectProofMethodsEvenWhenEnabled() {
        rebuildServiceWith(new AuthenticationMethodRegistry(Arrays.asList(
                passkeyHandler, new RecordingPasswordHandler(authenticatedIdentity("42")))));
        saveLoginInteraction("interaction-begin-password", "csrf-begin-password");
        AuthenticationBeginCommandDTO command = new AuthenticationBeginCommandDTO();
        command.setType("authentication.begin");
        command.setMethod("PASSWORD");
        AuthorizationInteractionResumeDTO request = resumeRequest("interaction-begin-password",
                "csrf-begin-password");
        request.setCommand(command);

        assertThrows(AuthorizationInteractionException.class, () -> service.resume(request));
        assertEquals(0, passkeyHandler.beginCount);
    }

    @Test
    void authenticationBeginSupportsLoginInteractionsWithoutAFlowSession() {
        saveLoginInteraction("interaction-begin-non-flow", "csrf-begin-non-flow");
        AuthenticationBeginCommandDTO command = new AuthenticationBeginCommandDTO();
        command.setType("authentication.begin");
        command.setMethod("PASSKEY");
        AuthorizationInteractionResumeDTO request = resumeRequest("interaction-begin-non-flow",
                "csrf-begin-non-flow");
        request.setCommand(command);
        when(registeredClientRepository.findByClientId("master")).thenReturn(registeredClient());
        when(applicationLoginPolicyQuery.findByApplicationId(ApplicationId.of("master")))
                .thenReturn(Optional.of(loginPolicy()));

        AuthorizationInteractionResumeResult result = service.resume(request);

        assertTrue(result.authenticationChallenge());
        assertEquals("challenge-1", ((Map<?, ?>) result.response().body()).get("challengeId"));
        assertEquals(1, passkeyHandler.beginCount);
        assertEquals("interaction-begin-non-flow", passkeyHandler.lastBeginRequest.interactionId());
    }

    /**
     * 决策 D5：未绑定引导由业务侧策略配置，经登录交互视图下发（框架不承载产品文案）。
     */
    @Test
    void interactionViewExposesConfiguredEnrollmentGuidance() {
        com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationVerificationPolicySnapshot
                guidance = new com.github.sparkzxl.oauth.administration.shared.contract.application
                .ApplicationVerificationPolicySnapshot("ALWAYS", Collections.emptySet(),
                new LinkedHashSet<>(Collections.singletonList("TOTP")), "TOTP", null, true,
                "请先在安全设置绑定 TOTP", "/user/setting");
        rebuildServiceWithVerificationPolicy((tenantId, appId) -> Optional.of(guidance));
        when(applicationLoginPolicyQuery.findByApplicationId(ApplicationId.of("master")))
                .thenReturn(Optional.of(loginPolicy("password")));
        saveLoginInteraction("interaction-guidance", "csrf-guidance");

        LoginInteractionVO view = service.getInteraction("interaction-guidance");

        assertNotNull(view.getVerificationEnrollmentGuidance());
        assertEquals("请先在安全设置绑定 TOTP", view.getVerificationEnrollmentGuidance().getMessage());
        assertEquals("/user/setting", view.getVerificationEnrollmentGuidance().getUrl());
    }

    /**
     * 用给定的附加验证策略查询重建服务，用于覆盖业务侧引导下发。
     *
     * @param query 附加验证策略查询
     */
    private void rebuildServiceWithVerificationPolicy(
            com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationVerificationPolicyQuery query) {
        AuthorizationEndpointRoute route = new AuthorizationEndpointRouteBuilder()
                .clientRepository(registeredClientRepository)
                .authorizationService(new InMemoryAuthorizationService())
                .build();
        AuthorizationInteractionOrchestrator orchestrator = new AuthorizationInteractionOrchestrator(
                interactionStore, null, new AuthorizationEndpointRenderers(null, null,
                new AuthorizationErrorRenderer(IamResponsePolicies.standard())), null, route);
        service = new AuthorizationInteractionServiceImpl(interactionStore, totpEnrollmentStore,
                applicationLoginPolicyQuery, registeredClientRepository, userDetailsService, orchestrator, null,
                registeredClientSnapshotQuery, scopePolicyQuery, authenticationMethodRegistry,
                methodResolver(verificationMethodRegistry), query);
    }

    @Test
    void interactionViewProjectsTheVerificationChallengeWithoutProofMaterial() {
        when(applicationLoginPolicyQuery.findByApplicationId(ApplicationId.of("master")))
                .thenReturn(Optional.of(loginPolicy("password,passkey")));
        verificationMethodRegistry = new VerificationMethodRegistry(Collections.singletonList(
                new RecordingVerificationHandler(VerificationMethod.SMS_OTP, true)));
        rebuildServiceWith(verificationMethodRegistry);
        saveVerificationChallengeInteraction("interaction-view", "csrf-view");

        LoginInteractionVO view = service.getInteraction("interaction-view");

        assertEquals(Boolean.TRUE, view.getVerificationRequired());
        assertEquals(LoginInteractionVO.ACTION_VERIFY, view.getExpectedAction());
        assertEquals("SMS_OTP", view.getVerificationMethod());
        assertEquals(Arrays.asList("TOTP", "SMS_OTP"), view.getVerificationMethods());
        assertEquals("138****1111", view.getVerificationMaskedTarget());
        assertEquals(Boolean.TRUE, view.getVerificationResendAvailable());
        assertEquals(Integer.valueOf(60), view.getVerificationResendAfterSeconds());
        assertEquals(Arrays.asList("PASSWORD", "PASSKEY"), view.getAuthenticationMethods());
        assertTrue(view.getFlowGroups().isEmpty());
        assertFalse(Arrays.stream(LoginInteractionVO.class.getDeclaredFields())
                .anyMatch(field -> field.getName().toLowerCase().startsWith("mfa")));
    }

    @Test
    void totpEnrollmentMaterialIsReturnedOnlyForTheOwningInteractionAndCsrf() {
        saveTotpEnrollmentInteraction("interaction-enroll", "csrf-enroll");
        when(totpEnrollmentStore.find("flow-exec-1")).thenReturn(Optional.of(enrollment("flow-exec-1", "42")));

        AuthorizationTotpEnrollmentVO enrollment = service.totpEnrollment("interaction-enroll", "csrf-enroll");

        assertEquals("otpauth://totp/AuthCloud:alice?secret=JBSWY3DPEHPK3PXP&issuer=AuthCloud",
                enrollment.getOtpAuthUri());
        assertTrue(enrollment.getExpiresIn() > 0);
        verify(totpEnrollmentStore).find("flow-exec-1");
    }

    @Test
    void totpEnrollmentMaterialRejectsWrongCsrfMissingReferenceAndForeignOwner() {
        saveTotpEnrollmentInteraction("interaction-enroll", "csrf-enroll");

        AuthorizationInteractionException wrongCsrf = assertThrows(AuthorizationInteractionException.class,
                () -> service.totpEnrollment("interaction-enroll", "csrf-other"));
        assertEquals("invalid_interaction", wrongCsrf.code());

        // 交互数据里没有绑定引用（普通附加验证挑战）：fail-closed，不暴露内部状态。
        saveVerificationChallengeInteraction("interaction-plain", "csrf-plain");
        AuthorizationInteractionException missingReference = assertThrows(AuthorizationInteractionException.class,
                () -> service.totpEnrollment("interaction-plain", "csrf-plain"));
        assertEquals("not_found", missingReference.code());

        // 引用存在但归属其它主体：同样按不存在处理，不返回一次性材料。
        when(totpEnrollmentStore.find("flow-exec-1")).thenReturn(Optional.of(enrollment("flow-exec-1", "99")));
        AuthorizationInteractionException foreignOwner = assertThrows(AuthorizationInteractionException.class,
                () -> service.totpEnrollment("interaction-enroll", "csrf-enroll"));
        assertEquals("not_found", foreignOwner.code());
    }

    @Test
    void interactionViewNeverCarriesOneTimeEnrollmentMaterial() {
        when(applicationLoginPolicyQuery.findByApplicationId(ApplicationId.of("master")))
                .thenReturn(Optional.of(loginPolicy("password")));
        saveTotpEnrollmentInteraction("interaction-enroll", "csrf-enroll");

        LoginInteractionVO view = service.getInteraction("interaction-enroll");

        assertEquals(Boolean.TRUE, view.getVerificationEnrollmentRequired());
        assertTrue(view.getVerificationPublicAttributes() == null
                || !view.getVerificationPublicAttributes().containsKey("otpAuthUri"));
        assertFalse(String.valueOf(view).contains("otpauth://"));
    }

    @Test
    void interactionViewProjectsServerDerivedFlowGroupStates() {
        when(applicationLoginPolicyQuery.findByApplicationId(ApplicationId.of("master")))
                .thenReturn(Optional.of(loginPolicy("password")));
        LinkedHashMap<String, Object> attributes = new LinkedHashMap<>();
        attributes.put(AuthorizationInteractionContext.ATTRIBUTE_CSRF_TOKEN, "csrf-groups");
        attributes.put(AuthorizationInteractionContext.ATTRIBUTE_FLOW_SESSION_REFERENCE, "flow-session-1");
        Map<String, Object> skipped = new LinkedHashMap<>();
        skipped.put("groupKey", "conditional-mfa");
        skipped.put("status", "SKIPPED");
        skipped.put("displayStatus", "SKIPPED_CONDITION");
        skipped.put("skipReason", "condition");
        skipped.put("attemptCount", 0);
        skipped.put("definitionVersion", 3);
        skipped.put("definitionHash", "hash-3");
        Map<String, Object> exhausted = new LinkedHashMap<>();
        exhausted.put("groupKey", "mfa-alternatives");
        exhausted.put("status", "ALTERNATIVE_EXHAUSTED");
        exhausted.put("displayStatus", "ALTERNATIVE_EXHAUSTED");
        exhausted.put("skipReason", "alternative_exhausted");
        exhausted.put("selectedExecutionKey", "webauthn");
        exhausted.put("attemptCount", 2);
        exhausted.put("definitionVersion", 3);
        attributes.put(AuthorizationInteractionContext.ATTRIBUTE_FLOW_GROUP_STATES,
                Arrays.asList(skipped, exhausted));
        interactionStore.save(new AuthorizationInteractionContext("interaction-groups", authorizationRequest(),
                "42", Instant.now(), Instant.now().plusSeconds(300), false, attributes));

        LoginInteractionVO view = service.getInteraction("interaction-groups");

        assertEquals(2, view.getFlowGroups().size());
        assertEquals("conditional-mfa", view.getFlowGroups().get(0).getGroupKey());
        assertEquals("SKIPPED_CONDITION", view.getFlowGroups().get(0).getDisplayStatus());
        assertEquals("condition", view.getFlowGroups().get(0).getSkipReason());
        assertEquals("mfa-alternatives", view.getFlowGroups().get(1).getGroupKey());
        assertEquals("ALTERNATIVE_EXHAUSTED", view.getFlowGroups().get(1).getDisplayStatus());
        assertEquals("webauthn", view.getFlowGroups().get(1).getSelectedExecutionKey());
        assertEquals(Integer.valueOf(2), view.getFlowGroups().get(1).getAttemptCount());
        assertEquals(Integer.valueOf(3), view.getFlowGroups().get(1).getDefinitionVersion());
    }

    @Test
    void resumeAuthenticationWithoutFlowCompletesInTheHost() {
        // 红线：认证不依赖 Flow。无 flowSessionReference 的交互必须由宿主自己完成凭据校验。
        rebuildServiceWith(new AuthenticationMethodRegistry(Arrays.asList(
                passkeyHandler, new RecordingPasswordHandler(authenticatedIdentity("42")))));
        saveLoginInteraction("interaction-non-flow", "csrf-non-flow");
        when(applicationLoginPolicyQuery.findByApplicationId(any(ApplicationId.class)))
                .thenReturn(Optional.of(loginPolicy()));
        when(registeredClientRepository.findByClientId("master")).thenReturn(registeredClient());
        AuthorizationInteractionResumeDTO request = resumeRequest("interaction-non-flow", "csrf-non-flow");
        request.setCommand(passwordCompleteCommand("alice", "secret-1"));
        request.setConsent(Boolean.TRUE);

        AuthorizationInteractionResumeResult result = service.resume(request);

        assertEquals(302, result.response().status());
        assertNotNull(result.authenticatedIdentity());
        assertEquals("42", result.authenticatedIdentity().principal().subject());
        // 非 Flow 路径同样按可信证据投影已登记 ACR（机制自报的 "pwd" 不会被采用）
        assertEquals("urn:spark-iam:acr:pwd", result.authenticatedIdentity().claims().get("acr"));
    }

    @Test
    void resumeAuthenticationInfrastructureFailureIsNotMisreportedAsInvalidCredentials() {
        rebuildServiceWith(new AuthenticationMethodRegistry(Arrays.asList(
                passkeyHandler, new ThrowingPasswordHandler())));
        saveLoginInteraction("interaction-password-failure", "csrf-password-failure");
        when(applicationLoginPolicyQuery.findByApplicationId(any(ApplicationId.class)))
                .thenReturn(Optional.of(loginPolicy()));
        when(registeredClientRepository.findByClientId("master")).thenReturn(registeredClient());
        AuthorizationInteractionResumeDTO request = resumeRequest("interaction-password-failure",
                "csrf-password-failure");
        request.setCommand(passwordCompleteCommand("alice", "secret-1"));

        AuthorizationInteractionException failure = assertThrows(AuthorizationInteractionException.class,
                () -> service.resume(request));

        assertEquals(OAuth2ErrorCodes.SERVER_ERROR, failure.code());
        assertNotNull(failure.getCause());
        assertTrue(interactionStore.findById("interaction-password-failure").isPresent());
    }

    @Test
    void missingTrustedSubjectIsIdentityUnresolvedInsteadOfGenericNotFound() {
        LinkedHashMap<String, Object> attributes = new LinkedHashMap<>();
        attributes.put(AuthorizationInteractionContext.ATTRIBUTE_CSRF_TOKEN, "csrf-subject");
        interactionStore.save(new AuthorizationInteractionContext("interaction-missing-subject",
                authorizationRequest(), "missing-subject", Instant.now(),
                Instant.now().plusSeconds(300), false, attributes));
        when(userDetailsService.loadBySubject("missing-subject")).thenThrow(
                new UserIdentityNotFoundException(UserIdentityNotFoundException.Reason.USER_NOT_FOUND));

        AuthorizationInteractionException failure = assertThrows(AuthorizationInteractionException.class,
                () -> service.resume(resumeRequest("interaction-missing-subject", "csrf-subject")));

        assertEquals(OAuth2ErrorCodes.IDENTITY_UNRESOLVED, failure.code());
        assertEquals("USER_NOT_FOUND", failure.getMessage());
    }

    @Test
    void verificationCompletionWithoutFlowSessionFailsClosedInTheApolloFlowHost() {
        // Apollo 是 Flow 宿主：附加验证必须由执行链承载；无 Flow 会话时不得改走本地标准验证。
        saveLoginInteraction("interaction-non-flow-verify", "csrf-non-flow-verify");
        com.github.sparkzxl.oauth.iam.authorization.application.model.typed.VerificationCompleteCommandDTO command =
                new com.github.sparkzxl.oauth.iam.authorization.application.model.typed.VerificationCompleteCommandDTO();
        command.setType("verification.complete");
        command.setMethod("TOTP");
        com.github.sparkzxl.oauth.iam.authorization.application.model.typed.OtpVerificationProofDTO proof =
                new com.github.sparkzxl.oauth.iam.authorization.application.model.typed.OtpVerificationProofDTO();
        proof.setValue("123456");
        command.setProof(proof);
        AuthorizationInteractionResumeDTO request = resumeRequest("interaction-non-flow-verify",
                "csrf-non-flow-verify");
        request.setCommand(command);
        request.setConsent(Boolean.TRUE);

        assertThrows(AuthorizationInteractionException.class, () -> service.resume(request));
        assertTrue(interactionStore.findById("interaction-non-flow-verify").isPresent());
    }

    @Test
    void resumeVerificationBeginDispatchesThroughTheFlowResumePath() {
        saveFlowVerificationInteraction("interaction-switch", "csrf-switch");
        rebuildServiceWithVerificationBeginChallenge(authenticatedIdentity("42"));
        when(registeredClientRepository.findByClientId("master")).thenReturn(registeredClient());
        VerificationBeginCommandDTO command = new VerificationBeginCommandDTO();
        command.setType("verification.begin");
        command.setMethod("SMS_OTP");
        AuthorizationInteractionResumeDTO request = resumeRequest("interaction-switch", "csrf-switch");
        request.setCommand(command);

        AuthorizationInteractionResumeResult result = service.resume(request);

        assertEquals(200, result.response().status());
        assertNull(result.authenticatedIdentity());
        assertTrue(result.authenticationChallenge());
        assertTrue(interactionStore.findById("interaction-switch").isPresent());
    }

    @Test
    void resumeVerificationBeginRejectsMethodsThatCannotPerformVerification() {
        saveFlowVerificationInteraction("interaction-switch-invalid", "csrf-switch-invalid");
        VerificationBeginCommandDTO command = new VerificationBeginCommandDTO();
        command.setType("verification.begin");
        command.setMethod("PASSWORD");
        AuthorizationInteractionResumeDTO request = resumeRequest("interaction-switch-invalid",
                "csrf-switch-invalid");
        request.setCommand(command);

        assertThrows(AuthorizationInteractionException.class, () -> service.resume(request));
        assertTrue(interactionStore.findById("interaction-switch-invalid").isPresent());
    }

    private AuthorizationInteractionResumeDTO resumeRequest(String interactionId, String csrfToken) {
        AuthorizationInteractionResumeDTO request = new AuthorizationInteractionResumeDTO();
        request.setInteractionId(interactionId);
        request.setCsrfToken(csrfToken);
        return request;
    }

    /**
     * 真机回归：宿主在交互之外完成密码认证后执行链暂停在附加验证。
     *
     * <p>交互必须把本次已认证身份与主体写回服务端状态，否则 {@code verification.complete}
     * 解析不到可信主体，只能 fail-closed（§9.16 P0-1 的边界）。</p>
     */
    @Test
    void flowSuspendedVerificationKeepsTheAuthenticatedIdentityAndAdvancesTheStep() {
        when(applicationLoginPolicyQuery.findByApplicationId(ApplicationId.of("master")))
                .thenReturn(Optional.of(loginPolicy("password")));
        when(registeredClientRepository.findByClientId("master")).thenReturn(registeredClient());
        rebuildServiceWithFlowSuspension(authenticatedIdentity("42"));
        saveLoginInteraction("interaction-mfa", "csrf-mfa");
        AuthorizationInteractionResumeDTO passwordRequest = resumeRequest("interaction-mfa", "csrf-mfa");
        passwordRequest.setCommand(passwordCompleteCommand("alice", "secret-1"));

        AuthorizationInteractionResumeResult passwordResult = service.resume(passwordRequest);

        assertEquals("verification_required", ((Map<?, ?>) passwordResult.response().body()).get("type"));
        AuthorizationInteractionContext suspended = interactionStore.findById("interaction-mfa").orElse(null);
        assertNotNull(suspended);
        assertEquals(AuthorizationInteractionStep.VERIFICATION, suspended.step());
        assertEquals("flow-session-verify", suspended.flowSessionReference());
        assertNotNull(suspended.authenticatedIdentity());
        assertEquals("42", suspended.authenticatedIdentity().principal().subject());
        assertEquals("42", suspended.subject());
    }

    /**
     * 真机回归：暂停后提交 TOTP 能解析出可信主体并继续签发授权码。
     *
     * <p>覆盖"密码 → 附加验证 → 授权码"在同一条宿主交互上的完整衔接。</p>
     */
    @Test
    void flowVerificationCompletionUsesTheStoredSubjectAndIssuesTheAuthorizationCode() {
        when(applicationLoginPolicyQuery.findByApplicationId(ApplicationId.of("master")))
                .thenReturn(Optional.of(loginPolicy("password")));
        when(registeredClientRepository.findByClientId("master")).thenReturn(registeredClient());
        rebuildServiceWithFlowSuspension(authenticatedIdentity("42"));
        saveLoginInteraction("interaction-mfa-complete", "csrf-mfa-complete");
        AuthorizationInteractionResumeDTO passwordRequest =
                resumeRequest("interaction-mfa-complete", "csrf-mfa-complete");
        passwordRequest.setCommand(passwordCompleteCommand("alice", "secret-1"));
        service.resume(passwordRequest);
        AuthorizationInteractionContext suspended =
                interactionStore.findById("interaction-mfa-complete").orElseThrow(IllegalStateException::new);
        VerificationCompleteCommandDTO verification = new VerificationCompleteCommandDTO();
        verification.setType("verification.complete");
        verification.setMethod("TOTP");
        OtpVerificationProofDTO otp = new OtpVerificationProofDTO();
        otp.setKind("otp");
        otp.setValue("123456");
        verification.setProof(otp);
        AuthorizationInteractionResumeDTO verificationRequest =
                resumeRequest("interaction-mfa-complete", suspended.csrfToken());
        verificationRequest.setCommand(verification);

        AuthorizationInteractionResumeResult verificationResult = service.resume(verificationRequest);

        assertEquals(302, verificationResult.response().status());
        assertTrue(verificationResult.response().headers().get("Location").startsWith(
                "https://client.example.com/callback?code="));
    }

    /**
     * 重建服务：宿主密码认证 + TOTP 附加验证 + 会在附加验证处暂停的编排替身。
     *
     * @param identity 宿主完成密码认证后返回的身份
     */
    private void rebuildServiceWithFlowSuspension(AuthenticatedIdentity identity) {
        Map<String, Object> challenge = new LinkedHashMap<>();
        challenge.put("method", "TOTP");
        challenge.put("allowedMethods", Collections.singletonList("TOTP"));
        AuthorizationEndpointRoute route = new AuthorizationEndpointRouteBuilder()
                .clientRepository(registeredClientRepository)
                .authorizationService(new InMemoryAuthorizationService())
                .interactionOrchestrator(new SuspendingInteractionOrchestrator(challenge, identity))
                .build();
        AuthorizationInteractionOrchestrator orchestrator = new AuthorizationInteractionOrchestrator(
                interactionStore, null, new AuthorizationEndpointRenderers(null, null,
                new AuthorizationErrorRenderer(IamResponsePolicies.standard())), null, route);
        service = new AuthorizationInteractionServiceImpl(interactionStore, totpEnrollmentStore, applicationLoginPolicyQuery,
                registeredClientRepository, userDetailsService, orchestrator, null,
                registeredClientSnapshotQuery, scopePolicyQuery,
                new AuthenticationMethodRegistry(Arrays.asList(passkeyHandler,
                        new RecordingPasswordHandler(identity))),
                methodResolver(new VerificationMethodRegistry(Collections.singletonList(
                        new RecordingTotpVerificationHandler()))),
                (tenantId, appId) -> Optional.empty());
    }

    /**
     * 重建服务：verification.begin 后 Flow 再次返回 verification challenge 的编排替身。
     *
     * @param identity 已完成主体认证的身份
     */
    private void rebuildServiceWithVerificationBeginChallenge(AuthenticatedIdentity identity) {
        Map<String, Object> challenge = new LinkedHashMap<>();
        challenge.put("method", "SMS_OTP");
        challenge.put("allowedMethods", Collections.singletonList("SMS_OTP"));
        AuthorizationEndpointRoute route = new AuthorizationEndpointRouteBuilder()
                .clientRepository(registeredClientRepository)
                .authorizationService(new InMemoryAuthorizationService())
                .interactionOrchestrator(new RechallengeInteractionOrchestrator(challenge, identity))
                .build();
        AuthorizationInteractionOrchestrator orchestrator = new AuthorizationInteractionOrchestrator(
                interactionStore, null, new AuthorizationEndpointRenderers(null, null,
                new AuthorizationErrorRenderer(IamResponsePolicies.standard())), null, route);
        service = new AuthorizationInteractionServiceImpl(interactionStore, totpEnrollmentStore,
                applicationLoginPolicyQuery, registeredClientRepository, userDetailsService, orchestrator, null,
                registeredClientSnapshotQuery, scopePolicyQuery, authenticationMethodRegistry,
                methodResolver(verificationMethodRegistry), (tenantId, appId) -> Optional.empty());
    }

    private void saveConsentInteraction(String interactionId, String csrfToken, AuthenticatedIdentity identity) {
        LinkedHashMap<String, Object> attributes = new LinkedHashMap<>();
        attributes.put(AuthorizationInteractionContext.ATTRIBUTE_CSRF_TOKEN, csrfToken);
        AuthorizationInteractionContext context = new AuthorizationInteractionContext(interactionId,
                authorizationRequest(), identity.principal().subject(), Instant.now(),
                Instant.now().plusSeconds(300), false, attributes).advanceToConsent(identity);
        interactionStore.save(context);
    }

    private void saveFlowVerificationInteraction(String interactionId, String csrfToken) {
        LinkedHashMap<String, Object> attributes = new LinkedHashMap<>();
        attributes.put(AuthorizationInteractionContext.ATTRIBUTE_CSRF_TOKEN, csrfToken);
        attributes.put(AuthorizationInteractionContext.ATTRIBUTE_FLOW_SESSION_REFERENCE, "flow-session-1");
        interactionStore.save(new AuthorizationInteractionContext(interactionId, authorizationRequest(), "42",
                Instant.now(), Instant.now().plusSeconds(300), false, attributes));
    }

    private void saveVerificationChallengeInteraction(String interactionId, String csrfToken) {
        LinkedHashMap<String, Object> attributes = new LinkedHashMap<>();
        attributes.put(AuthorizationInteractionContext.ATTRIBUTE_CSRF_TOKEN, csrfToken);
        attributes.put(AuthorizationInteractionContext.ATTRIBUTE_FLOW_SESSION_REFERENCE, "flow-session-1");
        Map<String, Object> challenge = new LinkedHashMap<>();
        challenge.put("method", "SMS_OTP");
        challenge.put("maskedTarget", "138****1111");
        challenge.put("allowedMethods", new LinkedHashSet<>(Arrays.asList("TOTP", "SMS_OTP")));
        challenge.put("maskedTargets", Collections.singletonMap("SMS_OTP", "138****1111"));
        challenge.put("publicAttributes", Collections.singletonMap("resendAfterSeconds", 60));
        attributes.put(AuthorizationInteractionContext.ATTRIBUTE_INTERACTION_CHALLENGE_DATA, challenge);
        AuthenticatedIdentity identity = authenticatedIdentity("42");
        interactionStore.save(new AuthorizationInteractionContext(interactionId, authorizationRequest(), "42",
                Instant.now(), Instant.now().plusSeconds(300), false, attributes)
                .advanceToVerification(identity, "challenge-1"));
    }

    /**
     * 保存一个"待绑定 TOTP"的附加验证交互：挑战数据只带不透明绑定引用，不带任何 secret。
     *
     * @param interactionId 交互标识
     * @param csrfToken     CSRF 令牌
     */
    private void saveTotpEnrollmentInteraction(String interactionId, String csrfToken) {
        LinkedHashMap<String, Object> attributes = new LinkedHashMap<>();
        attributes.put(AuthorizationInteractionContext.ATTRIBUTE_CSRF_TOKEN, csrfToken);
        attributes.put(AuthorizationInteractionContext.ATTRIBUTE_FLOW_SESSION_REFERENCE, "flow-session-1");
        attributes.put(SparkOauthContextBinder.TENANT_ID_KEY, "master");
        Map<String, Object> challenge = new LinkedHashMap<>();
        challenge.put("method", "TOTP");
        challenge.put("allowedMethods", new LinkedHashSet<>(Collections.singletonList("TOTP")));
        challenge.put("enrollmentRequired", Boolean.TRUE);
        challenge.put(TrustedInteractionAttributes.KEY_ENROLLMENT_REFERENCE, "flow-exec-1");
        attributes.put(AuthorizationInteractionContext.ATTRIBUTE_INTERACTION_CHALLENGE_DATA, challenge);
        AuthenticatedIdentity identity = authenticatedIdentity("42");
        interactionStore.save(new AuthorizationInteractionContext(interactionId, authorizationRequest(), "42",
                Instant.now(), Instant.now().plusSeconds(300), false, attributes)
                .advanceToVerification(identity, "challenge-1"));
    }

    /**
     * 构造与 {@link #saveTotpEnrollmentInteraction} 归属一致的待确认绑定。
     *
     * @param interactionId 绑定引用的主体（Flow 执行标识）
     * @param subject       绑定主体
     * @return 待确认绑定
     */
    private static InteractionTotpEnrollment enrollment(String interactionId, String subject) {
        return new InteractionTotpEnrollment(interactionId, subject, "master", "master", "JBSWY3DPEHPK3PXP",
                "otpauth://totp/AuthCloud:alice?secret=JBSWY3DPEHPK3PXP&issuer=AuthCloud",
                Instant.now().plusSeconds(120));
    }

    /**
     * 用给定的附加验证注册表重建服务，用于覆盖方法级展示逻辑。
     *
     * @param registry 附加验证方法注册表
     */
    private void rebuildServiceWith(VerificationMethodRegistry registry) {
        AuthorizationEndpointRoute route = new AuthorizationEndpointRouteBuilder()
                .clientRepository(registeredClientRepository)
                .authorizationService(new InMemoryAuthorizationService())
                .build();
        AuthorizationInteractionOrchestrator orchestrator = new AuthorizationInteractionOrchestrator(
                interactionStore, null, new AuthorizationEndpointRenderers(null, null,
                new AuthorizationErrorRenderer(IamResponsePolicies.standard())), null, route);
        service = new AuthorizationInteractionServiceImpl(interactionStore, totpEnrollmentStore, applicationLoginPolicyQuery,
                registeredClientRepository, userDetailsService, orchestrator, null,
                registeredClientSnapshotQuery, scopePolicyQuery, authenticationMethodRegistry,
                methodResolver(registry), (tenantId, appId) -> Optional.empty());
    }

    /**
     * 用给定的附加验证注册表创建方法解析器。
     *
     * @param registry 附加验证方法注册表
     * @return 附加验证方法解析器
     */
    private static VerificationMethodResolver methodResolver(VerificationMethodRegistry registry) {
        return new VerificationMethodResolver(registry);
    }

    /**
     * 用给定的认证方法注册表重建服务。
     *
     * @param registry 认证方法注册表
     */
    private void rebuildServiceWith(AuthenticationMethodRegistry registry) {
        AuthorizationEndpointRoute route = new AuthorizationEndpointRouteBuilder()
                .clientRepository(registeredClientRepository)
                .authorizationService(new InMemoryAuthorizationService())
                .build();
        AuthorizationInteractionOrchestrator orchestrator = new AuthorizationInteractionOrchestrator(
                interactionStore, null, new AuthorizationEndpointRenderers(null, null,
                new AuthorizationErrorRenderer(IamResponsePolicies.standard())), null, route);
        service = new AuthorizationInteractionServiceImpl(interactionStore, totpEnrollmentStore, applicationLoginPolicyQuery,
                registeredClientRepository, userDetailsService, orchestrator, null,
                registeredClientSnapshotQuery, scopePolicyQuery, registry,
                methodResolver(verificationMethodRegistry),
                (tenantId, appId) -> Optional.empty());
    }

    /**
     * 记录并返回固定身份的密码认证处理器（非 Flow 路径用）。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    private static final class RecordingPasswordHandler implements AuthenticationMethodHandler {

        private final AuthenticatedIdentity identity;

        private RecordingPasswordHandler(AuthenticatedIdentity identity) {
            this.identity = identity;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public AuthenticationMethodDescriptor descriptor() {
            return new AuthenticationMethodDescriptor(AuthenticationMethod.PASSWORD,
                    AuthenticationInteractionMode.DIRECT_PROOF, true);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public AuthenticationResult authenticate(AuthenticationRequest request) {
            return new AuthenticationResult(identity,
                    new com.github.sparkzxl.iam.authentication.AuthenticationEvidence(AuthenticationMethod.PASSWORD,
                            identity, request.tenantId(), request.clientId(), request.now(), "pwd",
                            Collections.singleton("pwd")));
        }
    }

    /**
     * Throwing密码处理器。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    private static final class ThrowingPasswordHandler implements AuthenticationMethodHandler {

        /**
         * {@inheritDoc}
         */
        @Override
        public AuthenticationMethodDescriptor descriptor() {
            return new AuthenticationMethodDescriptor(AuthenticationMethod.PASSWORD,
                    AuthenticationInteractionMode.DIRECT_PROOF, true);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public AuthenticationResult authenticate(AuthenticationRequest request) {
            throw new IllegalStateException("credential store unavailable");
        }
    }

    /**
     * RecordingVerification处理器。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    private static final class RecordingVerificationHandler implements VerificationMethodHandler {

        private final VerificationMethod method;
        private final boolean supportsResend;

        private RecordingVerificationHandler(VerificationMethod method, boolean supportsResend) {
            this.method = method;
            this.supportsResend = supportsResend;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public VerificationMethodDescriptor descriptor() {
            return new VerificationMethodDescriptor(method, false, supportsResend);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public VerificationResult verify(VerificationRequest request) {
            throw new UnsupportedOperationException();
        }
    }

    private void saveLoginInteraction(String interactionId, String csrfToken) {
        LinkedHashMap<String, Object> attributes = new LinkedHashMap<>();
        attributes.put(AuthorizationInteractionContext.ATTRIBUTE_CSRF_TOKEN, csrfToken);
        interactionStore.save(new AuthorizationInteractionContext(interactionId, authorizationRequest(), null,
                Instant.now(), Instant.now().plusSeconds(300), false, attributes));
    }

    private com.github.sparkzxl.oauth.iam.authorization.application.model.typed.AuthenticationCompleteCommandDTO
    passwordCompleteCommand(String username, String password) {
        com.github.sparkzxl.oauth.iam.authorization.application.model.typed.PasswordAuthenticationProofDTO proof =
                new com.github.sparkzxl.oauth.iam.authorization.application.model.typed.PasswordAuthenticationProofDTO();
        proof.setKind("password");
        proof.setUsername(username);
        proof.setPassword(password.toCharArray());
        com.github.sparkzxl.oauth.iam.authorization.application.model.typed.AuthenticationCompleteCommandDTO command =
                new com.github.sparkzxl.oauth.iam.authorization.application.model.typed.AuthenticationCompleteCommandDTO();
        command.setType("authentication.complete");
        command.setMethod("PASSWORD");
        command.setProof(proof);
        return command;
    }


    private void saveFlowLoginInteraction(String interactionId, String csrfToken) {
        LinkedHashMap<String, Object> attributes = new LinkedHashMap<>();
        attributes.put(AuthorizationInteractionContext.ATTRIBUTE_CSRF_TOKEN, csrfToken);
        attributes.put(AuthorizationInteractionContext.ATTRIBUTE_FLOW_SESSION_REFERENCE, "flow-session-begin");
        interactionStore.save(new AuthorizationInteractionContext(interactionId, authorizationRequest(), null,
                Instant.now(), Instant.now().plusSeconds(300), false, attributes));
    }

    private LoginPolicySnapshot loginPolicy() {
        return loginPolicy("password,passkey");
    }

    private LoginPolicySnapshot loginPolicy(String enabledLoginMethods) {
        return new LoginPolicySnapshot(ApplicationId.of("master"), TenantId.of("tenant-a"),
                "Master", "WEB", null, enabledLoginMethods, null);
    }

    private AuthorizationEndpointRequest authorizationRequest() {
        return new AuthorizationEndpointRequest("master", "code", "https://client.example.com/callback",
                Collections.singleton("openid"), "state", "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM", "S256");
    }

    private RegisteredClient registeredClient() {
        return RegisteredClient.builder("master")
                .clientName("Master")
                .redirectUris(new LinkedHashSet<>(Collections.singletonList("https://client.example.com/callback")))
                .scopes(new LinkedHashSet<>(Collections.singletonList("openid")))
                .grantTypes(Collections.singleton(OAuth2Grant.AUTHORIZATION_CODE))
                .responseTypes(Collections.singleton("code"))
                .clientAuthenticationMethod("none")
                .attributes(Collections.singletonMap("tenant_id", "tenant-a"))
                .requirePkce(Boolean.TRUE)
                .codeChallengeMethods(Collections.singleton("S256"))
                .autoApprove(Boolean.FALSE)
                .build();
    }

    private AuthenticatedIdentity authenticatedIdentity(String subject) {
        return new AuthenticatedIdentity(new IdentityPrincipal(subject, "alice", "Alice", null, "tenant-a",
                Collections.<String, Object>emptyMap()), Collections.<String>emptySet(), Instant.now(),
                Collections.<String, Object>emptyMap());
    }

    /**
     * Recording认证处理器。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    private static final class RecordingAuthenticationHandler implements AuthenticationMethodHandler {

        private int beginCount;
        private AuthenticationBeginRequest lastBeginRequest;

        /**
         * {@inheritDoc}
         */
        @Override
        public AuthenticationMethodDescriptor descriptor() {
            return new AuthenticationMethodDescriptor(AuthenticationMethod.PASSKEY,
                    AuthenticationInteractionMode.CHALLENGE_RESPONSE, true);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public AuthenticationResult authenticate(AuthenticationRequest request) {
            throw new UnsupportedOperationException();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public AuthenticationChallenge begin(AuthenticationBeginRequest request) {
            beginCount++;
            lastBeginRequest = request;
            return new AuthenticationChallenge(AuthenticationMethod.PASSKEY, "challenge-1",
                    "{\"publicKey\":{\"rpId\":\"login.example.com\"}}", Instant.now().plusSeconds(120));
        }
    }

    /**
     * 固定返回 TOTP 校验成功的附加验证处理器，用于覆盖暂停后的恢复衔接。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    private static final class RecordingTotpVerificationHandler implements VerificationMethodHandler {

        /**
         * {@inheritDoc}
         */
        @Override
        public VerificationMethodDescriptor descriptor() {
            return new VerificationMethodDescriptor(VerificationMethod.TOTP, false, false);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public VerificationResult verify(VerificationRequest request) {
            return new VerificationResult(new VerificationEvidence(VerificationMethod.TOTP,
                    request.identity().principal().subject(), request.tenantId(), request.clientId(),
                    Instant.now(), "urn:spark-iam:acr:mfa", Collections.singleton("otp")));
        }
    }

    /**
     * 首次评估暂停在附加验证、恢复后判定完成的协议核心编排替身。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    private static final class SuspendingInteractionOrchestrator
            implements com.github.sparkzxl.iam.server.interaction.AuthorizationInteractionOrchestrator {

        private final Map<String, Object> challengeData;
        private final AuthenticatedIdentity identity;

        private SuspendingInteractionOrchestrator(Map<String, Object> challengeData,
                                                  AuthenticatedIdentity identity) {
            this.challengeData = challengeData;
            this.identity = identity;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public AuthorizationInteractionOutcome evaluate(AuthorizationInteractionRequest request) {
            return AuthorizationInteractionOutcome.InteractionRequired.of("flow-session-verify",
                    OAuth2ErrorCodes.VERIFICATION_REQUIRED, challengeData, identity);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public AuthorizationInteractionOutcome resume(AuthorizationInteractionResume resume) {
            return AuthorizationInteractionOutcome.Completed.of(identity, null);
        }
    }

    /**
     * verification.begin 恢复后仍返回附加验证挑战的编排替身。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    private static final class RechallengeInteractionOrchestrator
            implements com.github.sparkzxl.iam.server.interaction.AuthorizationInteractionOrchestrator {

        private final Map<String, Object> challengeData;
        private final AuthenticatedIdentity identity;

        private RechallengeInteractionOrchestrator(Map<String, Object> challengeData,
                                                   AuthenticatedIdentity identity) {
            this.challengeData = challengeData;
            this.identity = identity;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public AuthorizationInteractionOutcome evaluate(AuthorizationInteractionRequest request) {
            return AuthorizationInteractionOutcome.InteractionRequired.of("flow-session-verify",
                    OAuth2ErrorCodes.VERIFICATION_REQUIRED, challengeData, identity);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public AuthorizationInteractionOutcome resume(AuthorizationInteractionResume resume) {
            return AuthorizationInteractionOutcome.InteractionRequired.of("flow-session-switch",
                    OAuth2ErrorCodes.VERIFICATION_REQUIRED, challengeData, identity);
        }
    }
}
