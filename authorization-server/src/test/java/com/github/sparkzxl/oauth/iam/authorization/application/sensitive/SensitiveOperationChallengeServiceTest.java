package com.github.sparkzxl.oauth.iam.authorization.application.sensitive;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.server.operation.OperationConfirmationEvidence;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.oauth.iam.authorization.application.exception.SensitiveOperationException;
import com.github.sparkzxl.oauth.iam.authorization.application.port.AdminAuthenticatedIdentityProvider;

/**
 * SensitiveOperationChallengeService 单元测试：创建拒绝路径、验证计次与成功即焚。
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
class SensitiveOperationChallengeServiceTest {

    private static final Instant NOW = Instant.parse("2026-10-31T01:00:00Z");
    private static final String WORK_TENANT = "tenant-work";
    private static final String HOME_TENANT = "tenant-home";
    private static final String SUBJECT = "42";
    private static final String CLIENT_ID = "master";

    private SensitiveOperationChallengeStore challengeStore;
    private SensitiveOperationEvidenceTracker evidenceTracker;
    private ApolloSensitiveOperationPolicy policy;
    private ApolloSensitiveOperationConfirmationAdapter confirmationAdapter;
    private SensitiveOperationFactorService factorService;
    private SensitiveOperationAuditPublisher auditPublisher;
    private AdminAuthenticatedIdentityProvider identityProvider;
    private CurrentTenantProvider currentTenantProvider;
    private SensitiveOperationTargetLabelProvider targetLabelProvider;
    private com.github.sparkzxl.oauth.iam.authorization.infrastructure.properties.SensitiveOperationProperties properties;
    private com.github.sparkzxl.oauth.iam.authorization.application.port.StepUpKnowledgeVerifier knowledgeVerifier;
    private SensitiveOperationChallengeService service;

    @BeforeEach
    void setUp() {
        challengeStore = mock(SensitiveOperationChallengeStore.class);
        evidenceTracker = mock(SensitiveOperationEvidenceTracker.class);
        policy = new ApolloSensitiveOperationPolicy(new com.github.sparkzxl.iam.authentication.VerificationMethodRegistry(
                java.util.Arrays.asList(
                        stubHandler(com.github.sparkzxl.iam.authentication.VerificationMethod.TOTP),
                        stubHandler(com.github.sparkzxl.iam.authentication.VerificationMethod.SMS_OTP),
                        stubHandler(com.github.sparkzxl.iam.authentication.VerificationMethod.WEBAUTHN))));
        confirmationAdapter = mock(ApolloSensitiveOperationConfirmationAdapter.class);
        factorService = mock(SensitiveOperationFactorService.class);
        knowledgeVerifier = mock(com.github.sparkzxl.oauth.iam.authorization.application.port.StepUpKnowledgeVerifier.class);
        auditPublisher = mock(SensitiveOperationAuditPublisher.class);
        identityProvider = mock(AdminAuthenticatedIdentityProvider.class);
        currentTenantProvider = mock(CurrentTenantProvider.class);
        targetLabelProvider = mock(SensitiveOperationTargetLabelProvider.class);
        lenient().when(targetLabelProvider.label(any(), anyString())).thenReturn(Optional.empty());
        properties = new com.github.sparkzxl.oauth.iam.authorization.infrastructure.properties.SensitiveOperationProperties();
        service = new SensitiveOperationChallengeService(challengeStore, evidenceTracker, policy,
                confirmationAdapter, factorService, auditPublisher, identityProvider,
                currentTenantProvider, targetLabelProvider, properties::isEnabled,
                knowledgeVerifier, Clock.fixed(NOW, ZoneOffset.UTC));
        lenient().when(identityProvider.requiredIdentity()).thenReturn(identity());
        lenient().when(identityProvider.requiredClientId()).thenReturn(CLIENT_ID);
        lenient().when(currentTenantProvider.currentTenantId()).thenReturn(WORK_TENANT);
        lenient().when(factorService.availablePossessionMethods(eq(HOME_TENANT), anyLong()))
                .thenReturn(new LinkedHashSet<>(java.util.Arrays.asList("TOTP", "WEBAUTHN")));
        lenient().when(factorService.beginWebAuthn(anyString(), anyString(), anyString(), any(), anyString()))
                .thenReturn(java.util.Collections.singletonMap("options", java.util.Collections.emptyMap()));
        lenient().when(factorService.knowledgeEvidence(any(), anyString())).thenReturn(
                Optional.of(new com.github.sparkzxl.iam.core.assurance.FactorEvidence(SUBJECT,
                        HOME_TENANT, CLIENT_ID, "PASSWORD",
                        Collections.singleton(com.github.sparkzxl.iam.core.assurance.FactorCategory.KNOWLEDGE),
                        false, NOW.minusSeconds(60))));
        lenient().when(challengeStore.tryAcquireCreateQuota(anyString(), anyInt(),
                anyLong())).thenReturn(true);
        lenient().when(challengeStore.find(anyString(), anyString(), anyString()))
                .thenReturn(Optional.of(challenge("TOTP")));
        lenient().when(challengeStore.consume(anyString(), anyString(), anyString()))
                .thenReturn(Optional.of(challenge("TOTP")));
    }

    private static long anyLong() {
        return org.mockito.ArgumentMatchers.anyLong();
    }

    @Test
    void createRejectsUnknownTypeAndBlankReference() {
        SensitiveOperationException unknown = assertThrows(SensitiveOperationException.class,
                () -> service.createChallenge("WORK_ORDER_EXECUTE", "WO-1", params(), null));
        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_INVALID_REQUEST,
                unknown.getErrorCode());

        SensitiveOperationException blank = assertThrows(SensitiveOperationException.class,
                () -> service.createChallenge("SQL_WORK_ORDER_EXECUTE", "  ", params(), null));
        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_INVALID_REQUEST,
                blank.getErrorCode());
    }

    @Test
    void createRejectsWithFactorRequiredWhenNoPossessionFactor() {
        when(factorService.availablePossessionMethods(eq(HOME_TENANT), anyLong()))
                .thenReturn(Collections.emptySet());
        SensitiveOperationException exception = assertThrows(SensitiveOperationException.class,
                () -> service.createChallenge("SQL_WORK_ORDER_EXECUTE", "WO-1", params(), null));
        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_FACTOR_REQUIRED,
                exception.getErrorCode());
        verify(auditPublisher).rejected(eq(WORK_TENANT), eq(SUBJECT), eq(CLIENT_ID),
                eq("SQL_WORK_ORDER_EXECUTE"), eq("WO-1"), anyString(), eq("FACTOR_REQUIRED"));
        verify(challengeStore, never()).save(any());
    }

    /**
     * 0013 §3.3：分支 A 死路整体移除——非密码会话不再拒绝创建，挑战照常建立并按
     * 默认方法口径下发知识步 hint；不出 REJECTED 审计。
     */
    @Test
    void createKeepsChallengingWithoutSessionKnowledgeAndHintsKnowledgeStep() {
        when(factorService.knowledgeEvidence(any(), anyString())).thenReturn(Optional.empty());

        SensitiveOperationChallengeService.SensitiveOperationChallengeView view =
                service.createChallenge("SQL_WORK_ORDER_EXECUTE", "WO-1", params(), null);

        assertTrue(view.isKnowledgeRequired(), "非密码会话 + 单持有类目方法必须 hint 知识步");
        verify(auditPublisher, never()).rejected(anyString(), anyString(), anyString(),
                anyString(), anyString(), anyString(), anyString());
        ArgumentCaptor<SensitiveOperationChallenge> captor =
                ArgumentCaptor.forClass(SensitiveOperationChallenge.class);
        verify(challengeStore).save(captor.capture());
        assertNull(captor.getValue().getKnowledgeVerifiedAt(), "新建挑战未完成知识步");
    }

    @Test
    void createIsRateLimitedAfterQuotaIsExhausted() {
        when(challengeStore.tryAcquireCreateQuota(anyString(), anyInt(), anyLong()))
                .thenReturn(false);
        SensitiveOperationException exception = assertThrows(SensitiveOperationException.class,
                () -> service.createChallenge("SQL_WORK_ORDER_EXECUTE", "WO-1", params(), null));
        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_RATE_LIMITED,
                exception.getErrorCode());
        verify(auditPublisher).rejected(anyString(), anyString(), anyString(), anyString(),
                anyString(), anyString(), eq("RATE_LIMITED"));
    }

    @Test
    void createSendsSmsAndSendsBeforePersistWhenSmsIsDefault() {
        // SMS 只适用于 Tier-2（Tier-1 要求 mfa-strong，仅 WEBAUTHN）。
        when(factorService.availablePossessionMethods(eq(HOME_TENANT), anyLong()))
                .thenReturn(new LinkedHashSet<>(java.util.Arrays.asList("SMS_OTP", "WEBAUTHN")));
        service.createChallenge("USER_PASSWORD_RESET", "123", params(), null);
        verify(factorService).sendSmsCode(eq(HOME_TENANT), anyLong(), eq(SUBJECT));
        ArgumentCaptor<SensitiveOperationChallenge> captor =
                ArgumentCaptor.forClass(SensitiveOperationChallenge.class);
        verify(challengeStore).save(captor.capture());
        assertEquals("SMS_OTP", captor.getValue().getDefaultMethod());
        assertEquals(WORK_TENANT, captor.getValue().getTenantId());
        verify(auditPublisher).challengeCreated(eq(WORK_TENANT), eq(SUBJECT), eq(CLIENT_ID),
                eq("USER_PASSWORD_RESET"), eq("123"), anyString());
    }

    /**
     * R3：Tier-1 只下发能达成 mfa-strong 的 WEBAUTHN，默认方法随之；TOTP 不得出现在可选方法里。
     */
    @Test
    void tierOneChallengeOffersOnlyStrongMethods() {
        service.createChallenge("SQL_WORK_ORDER_EXECUTE", "WO-1", params(), null);

        ArgumentCaptor<SensitiveOperationChallenge> captor =
                ArgumentCaptor.forClass(SensitiveOperationChallenge.class);
        verify(challengeStore).save(captor.capture());
        assertEquals(Collections.singleton("WEBAUTHN"), captor.getValue().getMethods());
        assertEquals("WEBAUTHN", captor.getValue().getDefaultMethod());
    }

    /**
     * R4：Tier-1 只有 TOTP 时按「无可用因子」拒绝，并引导绑定 Passkey（而不是让用户输完 TOTP 才失败）。
     */
    @Test
    void tierOneWithoutPasskeyRequiresBindingAPasskey() {
        when(factorService.availablePossessionMethods(eq(HOME_TENANT), anyLong()))
                .thenReturn(new LinkedHashSet<>(Collections.singletonList("TOTP")));

        SensitiveOperationException exception = assertThrows(SensitiveOperationException.class,
                () -> service.createChallenge("SQL_WORK_ORDER_EXECUTE", "WO-1", params(), null));

        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_FACTOR_REQUIRED, exception.getErrorCode());
        assertEquals(Collections.singletonList("WEBAUTHN"), exception.getDetails().get("bindableMethods"));
        verify(challengeStore, never()).save(any());
    }

    /**
     * R9：用户类场景的摘要用服务端解析的「姓名（账号）」替代不透明主键；审计仍记录原始引用。
     */
    @Test
    void userTargetSummaryUsesServerResolvedLabel() {
        when(targetLabelProvider.label(SensitiveOperationType.USER_PASSWORD_RESET, "123"))
                .thenReturn(Optional.of("演练目标（drill_target）"));

        SensitiveOperationChallengeService.SensitiveOperationChallengeView view =
                service.createChallenge("USER_PASSWORD_RESET", "123", params(), null);

        assertEquals("重置用户「演练目标（drill_target）」的密码", view.getSummary());
        verify(auditPublisher).challengeCreated(eq(WORK_TENANT), eq(SUBJECT), eq(CLIENT_ID),
                eq("USER_PASSWORD_RESET"), eq("123"), anyString());
    }

    /**
     * R4：Tier-2 无因子时可绑定方法含 TOTP（前端优先内嵌绑定 TOTP）。
     */
    @Test
    void tierTwoWithoutFactorsOffersTotpBinding() {
        when(factorService.availablePossessionMethods(eq(HOME_TENANT), anyLong()))
                .thenReturn(Collections.emptySet());

        SensitiveOperationException exception = assertThrows(SensitiveOperationException.class,
                () -> service.createChallenge("USER_PASSWORD_RESET", "123", params(), null));

        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_FACTOR_REQUIRED, exception.getErrorCode());
        assertEquals(java.util.Arrays.asList("TOTP", "SMS_OTP", "WEBAUTHN"),
                exception.getDetails().get("bindableMethods"));
    }

    @Test
    void verifySuccessConsumesChallengeAndMintsEvidence() {
        when(factorService.verifyTotp(eq(HOME_TENANT), anyLong(), eq(SUBJECT), eq(CLIENT_ID),
                eq("123456"))).thenReturn(possessionEvidence("TOTP"));
        OperationConfirmationEvidence confirmation = new OperationConfirmationEvidence(
                com.github.sparkzxl.iam.core.context.TenantId.of(HOME_TENANT), SUBJECT,
                "SQL_WORK_ORDER_EXECUTE", "WO-1", "hash", "urn:spark-iam:acr:mfa",
                new LinkedHashSet<>(Collections.singletonList("TOTP")), NOW, NOW.plusSeconds(300),
                "apollo-sensitive-operation-v1");
        when(confirmationAdapter.confirm(any(), any(), any(), any())).thenReturn(confirmation);

        SensitiveOperationChallengeService.SensitiveOperationVerifyView view =
                service.verifyChallenge("challenge-1", null, "123456", null);

        assertTrue(view.isVerified());
        assertEquals("urn:spark-iam:acr:mfa", view.getAchievedAcr());
        verify(challengeStore).consume(eq(WORK_TENANT), eq(SUBJECT), eq("challenge-1"));
        verify(evidenceTracker).record(eq(SUBJECT), eq("WO-1"), any(Duration.class));
        verify(evidenceTracker).markMinted(eq(HOME_TENANT), eq(SUBJECT),
                eq("SQL_WORK_ORDER_EXECUTE"), eq("WO-1"), eq("hash"));
        verify(auditPublisher).verified(eq(WORK_TENANT), eq(SUBJECT), eq(CLIENT_ID),
                eq("SQL_WORK_ORDER_EXECUTE"), eq("WO-1"), anyString(), anyString());
    }

    @Test
    void verifyCountsFailedAttemptsAndExpiresAfterMax() {
        when(factorService.verifyTotp(anyString(), anyLong(), anyString(), anyString(),
                eq("000000"))).thenThrow(new SensitiveOperationException(
                SensitiveOperationErrorCode.SENSITIVE_OPERATION_CODE_INVALID, "invalid"));
        when(challengeStore.recordFailedAttempt(anyString(), anyString(), anyString(), anyInt()))
                .thenReturn(4);

        SensitiveOperationException fourth = assertThrows(SensitiveOperationException.class,
                () -> service.verifyChallenge("challenge-1", "TOTP", "000000", null));
        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_CODE_INVALID,
                fourth.getErrorCode());
        assertEquals(1, fourth.getDetails().get("remainingAttempts"));

        when(challengeStore.recordFailedAttempt(anyString(), anyString(), anyString(), anyInt()))
                .thenReturn(5);
        SensitiveOperationException fifth = assertThrows(SensitiveOperationException.class,
                () -> service.verifyChallenge("challenge-1", "TOTP", "000000", null));
        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_CHALLENGE_EXPIRED,
                fifth.getErrorCode());
        verify(auditPublisher).rejected(anyString(), anyString(), anyString(), anyString(),
                anyString(), anyString(), eq("CODE_INVALID_MAX_ATTEMPTS"));
        // 051 评审修复：第 5 次失败也计入 D9 全局失败计数（此前超限短路漏计一轮）。
        verify(challengeStore, times(2)).recordGlobalFailure(eq(SUBJECT), anyInt(), anyLong(), anyLong());
    }

    @Test
    void verifyWebAuthnDoesNotRequireSixDigitCode() {
        // 051 评审修复：WEBAUTHN 以断言替代验证码——空 code 不再被 6 位校验拦截
        //（此前 DTO @NotBlank/@Pattern 使 Passkey 验证请求在 HTTP 层即 400）。
        SensitiveOperationChallenge webauthnChallenge = new SensitiveOperationChallenge("challenge-1",
                WORK_TENANT, SUBJECT, "SQL_WORK_ORDER_EXECUTE", "WO-1", params(), "hash",
                new LinkedHashSet<>(java.util.Arrays.asList("TOTP", "WEBAUTHN")), "WEBAUTHN",
                "执行 SQL 工单「WO-1」", NOW.minusSeconds(10), NOW.plusSeconds(290));
        when(challengeStore.find(anyString(), anyString(), anyString()))
                .thenReturn(Optional.of(webauthnChallenge));
        when(challengeStore.consume(anyString(), anyString(), anyString()))
                .thenReturn(Optional.of(webauthnChallenge));
        when(factorService.verifyWebAuthn(anyString(), anyString(), anyString(), any(),
                eq("challenge-1"), anyString())).thenReturn(possessionEvidence("WEBAUTHN"));
        OperationConfirmationEvidence confirmation = new OperationConfirmationEvidence(
                com.github.sparkzxl.iam.core.context.TenantId.of(HOME_TENANT), SUBJECT,
                "SQL_WORK_ORDER_EXECUTE", "WO-1", "hash", "urn:spark-iam:acr:mfa-strong",
                new LinkedHashSet<>(Collections.singletonList("WEBAUTHN")), NOW, NOW.plusSeconds(300),
                "apollo-sensitive-operation-v1");
        when(confirmationAdapter.confirm(any(), any(), any(), any())).thenReturn(confirmation);

        SensitiveOperationChallengeService.SensitiveOperationVerifyView view =
                service.verifyChallenge("challenge-1", "WEBAUTHN", "", "{\"id\":\"k\"}");

        assertTrue(view.isVerified());
        assertEquals("urn:spark-iam:acr:mfa-strong", view.getAchievedAcr());
        verify(factorService).verifyWebAuthn(anyString(), anyString(), anyString(), any(),
                eq("challenge-1"), eq("{\"id\":\"k\"}"));
        verify(factorService, never()).verifyTotp(anyString(), anyLong(), anyString(), anyString(),
                anyString());
    }

    /**
     * R3：因子已验证但不满足本操作要求时如实返回 ACR_UNAVAILABLE（审计 CONFIRMATION_FAILED），不再误报「已过期」。
     */
    @Test
    void confirmationFailureAfterVerificationIsReportedAsAcrUnavailable() {
        when(factorService.verifyTotp(eq(HOME_TENANT), anyLong(), eq(SUBJECT), eq(CLIENT_ID),
                eq("123456"))).thenReturn(possessionEvidence("TOTP"));
        when(confirmationAdapter.confirm(any(), any(), any(), any()))
                .thenThrow(new IllegalArgumentException("required assurance is not satisfied"));

        SensitiveOperationException exception = assertThrows(SensitiveOperationException.class,
                () -> service.verifyChallenge("challenge-1", null, "123456", null));

        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_ACR_UNAVAILABLE, exception.getErrorCode());
        verify(auditPublisher).rejected(eq(WORK_TENANT), eq(SUBJECT), eq(CLIENT_ID),
                eq("SQL_WORK_ORDER_EXECUTE"), eq("WO-1"), anyString(), eq("CONFIRMATION_FAILED"));
    }

    @Test
    void verifyFailsClosedWhenChallengeIsMissingOrAlreadyConsumed() {
        when(challengeStore.find(anyString(), anyString(), anyString())).thenReturn(Optional.empty());
        SensitiveOperationException missing = assertThrows(SensitiveOperationException.class,
                () -> service.verifyChallenge("challenge-1", null, "123456", null));
        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_CHALLENGE_EXPIRED,
                missing.getErrorCode());

        when(challengeStore.find(anyString(), anyString(), anyString()))
                .thenReturn(Optional.of(challenge("TOTP")));
        when(challengeStore.consume(anyString(), anyString(), anyString()))
                .thenReturn(Optional.empty());
        when(factorService.verifyTotp(anyString(), anyLong(), anyString(), anyString(),
                eq("123456"))).thenReturn(possessionEvidence("TOTP"));
        SensitiveOperationException consumed = assertThrows(SensitiveOperationException.class,
                () -> service.verifyChallenge("challenge-1", null, "123456", null));
        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_CHALLENGE_EXPIRED,
                consumed.getErrorCode());
        verify(confirmationAdapter, never()).confirm(any(), any(), any(), any());
    }

    @Test
    void verifyRejectsUnknownMethod() {
        SensitiveOperationException exception = assertThrows(SensitiveOperationException.class,
                () -> service.verifyChallenge("challenge-1", "EMAIL", "123456", null));
        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_INVALID_REQUEST,
                exception.getErrorCode());
    }

    private SensitiveOperationChallenge challenge(String method) {
        return new SensitiveOperationChallenge("challenge-1", WORK_TENANT, SUBJECT,
                "SQL_WORK_ORDER_EXECUTE", "WO-1", params(), "hash",
                new LinkedHashSet<>(Collections.singletonList(method)), method,
                "执行 SQL 工单「WO-1」", NOW.minusSeconds(10), NOW.plusSeconds(290));
    }

    private com.github.sparkzxl.iam.core.assurance.FactorEvidence possessionEvidence(String method) {
        return new com.github.sparkzxl.iam.core.assurance.FactorEvidence(SUBJECT, HOME_TENANT,
                CLIENT_ID, method,
                Collections.singleton(com.github.sparkzxl.iam.core.assurance.FactorCategory.POSSESSION),
                false, NOW);
    }

    /**
     * 最小方法处理器桩：只提供描述符供注册表登记，验证逻辑由因子服务桩承担。
     */
    private static com.github.sparkzxl.iam.authentication.VerificationMethodHandler stubHandler(
            com.github.sparkzxl.iam.authentication.VerificationMethod method) {
        return new com.github.sparkzxl.iam.authentication.VerificationMethodHandler() {
            @Override
            public com.github.sparkzxl.iam.authentication.VerificationMethodDescriptor descriptor() {
                return new com.github.sparkzxl.iam.authentication.VerificationMethodDescriptor(method,
                        true, false);
            }

            @Override
            public com.github.sparkzxl.iam.authentication.VerificationResult verify(
                    com.github.sparkzxl.iam.authentication.VerificationRequest request) {
                throw new UnsupportedOperationException("stub handler");
            }
        };
    }

    private static Map<String, String> params() {
        Map<String, String> params = new HashMap<>();
        params.put("id", "123");
        return params;
    }

    private AuthenticatedIdentity identity() {
        return new AuthenticatedIdentity(
                new IdentityPrincipal(SUBJECT, "alice", "Alice", null, HOME_TENANT,
                        Collections.emptyMap()), Collections.emptySet(), NOW.minusSeconds(60),
                Collections.singletonMap("amr", java.util.Arrays.asList("pwd")));
    }

    /**
     * 0013 §4.2：总开关关闭时挑战创建最前置短路——不出 REJECTED 审计、不计创建限流、
     * 不触达任何 Redis 脚本（生产集群 Proxy 下 CROSSSLOT 不再可能触发）。
     */
    @Test
    void createShortCircuitsWithDisabledWhenSwitchIsOff() {
        properties.setEnabled(false);

        SensitiveOperationException exception = assertThrows(SensitiveOperationException.class,
                () -> service.createChallenge("SQL_WORK_ORDER_EXECUTE", "WO-1", params(), null));

        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_DISABLED,
                exception.getErrorCode());
        verify(auditPublisher, never()).rejected(anyString(), anyString(), anyString(),
                anyString(), anyString(), anyString(), anyString());
        verify(challengeStore, never()).tryAcquireCreateQuota(anyString(), anyInt(), anyLong());
        verify(challengeStore, never()).save(any());
    }

    /**
     * 0013 §4.2：总开关关闭时验证入口同样短路，存量在途挑战一并作废语义。
     */
    @Test
    void verifyShortCircuitsWithDisabledWhenSwitchIsOff() {
        properties.setEnabled(false);

        SensitiveOperationException exception = assertThrows(SensitiveOperationException.class,
                () -> service.verifyChallenge("challenge-1", "TOTP", "123456", null));

        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_DISABLED,
                exception.getErrorCode());
        verify(auditPublisher, never()).rejected(anyString(), anyString(), anyString(),
                anyString(), anyString(), anyString(), anyString());
        verify(challengeStore, never()).find(anyString(), anyString(), anyString());
    }

    /**
     * 0013 §3.4 知识步：密码通过后单键 CAS 写回 knowledgeVerifiedAt，不重置共享预算、
     * 不计尝试次数。
     */
    @Test
    void verifyKnowledgeMarksChallengeAndKeepsAttemptBudget() {
        when(factorService.knowledgeEvidence(any(), anyString())).thenReturn(Optional.empty());
        when(challengeStore.find(eq(WORK_TENANT), eq(SUBJECT), eq("challenge-1")))
                .thenReturn(Optional.of(challenge("TOTP")));
        when(knowledgeVerifier.verify(eq(HOME_TENANT), anyLong(), eq("correct-horse")))
                .thenReturn(com.github.sparkzxl.oauth.iam.authorization.application.port.StepUpKnowledgeVerifier
                        .KnowledgeVerificationResult.VERIFIED);
        when(challengeStore.markKnowledgeVerified(eq(WORK_TENANT), eq(SUBJECT), eq("challenge-1"),
                any(), eq(NOW))).thenReturn(true);

        SensitiveOperationChallengeService.SensitiveOperationKnowledgeView view =
                service.verifyKnowledge("challenge-1", "correct-horse");

        assertTrue(view.isKnowledgeVerified());
        ArgumentCaptor<Instant> verifiedAt = ArgumentCaptor.forClass(Instant.class);
        verify(challengeStore).markKnowledgeVerified(eq(WORK_TENANT), eq(SUBJECT), eq("challenge-1"),
                any(), verifiedAt.capture());
        assertNotNull(verifiedAt.getValue());
        verify(challengeStore, never()).recordFailedAttempt(anyString(), anyString(), anyString(), anyInt());
        verify(challengeStore, never()).consume(anyString(), anyString(), anyString());
    }

    /**
     * 0013 §3.4：错密与码错共享 5 次预算（recordFailedAttempt 同一计数器），
     * 单次错密不出 REJECTED 审计。
     */
    @Test
    void verifyKnowledgeCountsWrongPasswordAgainstSharedBudget() {
        when(factorService.knowledgeEvidence(any(), anyString())).thenReturn(Optional.empty());
        when(challengeStore.find(eq(WORK_TENANT), eq(SUBJECT), eq("challenge-1")))
                .thenReturn(Optional.of(challenge("TOTP")));
        when(knowledgeVerifier.verify(eq(HOME_TENANT), anyLong(), eq("wrong-pass")))
                .thenReturn(com.github.sparkzxl.oauth.iam.authorization.application.port.StepUpKnowledgeVerifier
                        .KnowledgeVerificationResult.INVALID_CREDENTIAL);
        when(challengeStore.recordFailedAttempt(eq(WORK_TENANT), eq(SUBJECT), eq("challenge-1"),
                eq(5))).thenReturn(2);
        when(challengeStore.recordGlobalFailure(eq(SUBJECT), anyInt(), anyLong(), anyLong()))
                .thenReturn(false);

        SensitiveOperationException exception = assertThrows(SensitiveOperationException.class,
                () -> service.verifyKnowledge("challenge-1", "wrong-pass"));

        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_KNOWLEDGE_INVALID,
                exception.getErrorCode());
        assertEquals(3, exception.getDetails().get("remainingAttempts"));
        verify(auditPublisher, never()).rejected(anyString(), anyString(), anyString(),
                anyString(), anyString(), anyString(), anyString());
        verify(challengeStore, never()).markKnowledgeVerified(anyString(), anyString(), anyString(),
                any(), any());
    }

    /**
     * 0013 §3.4：第 5 次错误挑战整体作废（410）并出 KNOWLEDGE_MAX_ATTEMPTS 审计；
     * 错密计入 D9 全局失败（达阈值出 RATE_LIMITED_COOLDOWN 审计）。
     */
    @Test
    void verifyKnowledgeExpiresChallengeAtMaxAttemptsAndAudits() {
        when(factorService.knowledgeEvidence(any(), anyString())).thenReturn(Optional.empty());
        when(challengeStore.find(eq(WORK_TENANT), eq(SUBJECT), eq("challenge-1")))
                .thenReturn(Optional.of(challenge("TOTP")));
        when(knowledgeVerifier.verify(eq(HOME_TENANT), anyLong(), eq("wrong-pass")))
                .thenReturn(com.github.sparkzxl.oauth.iam.authorization.application.port.StepUpKnowledgeVerifier
                        .KnowledgeVerificationResult.INVALID_CREDENTIAL);
        when(challengeStore.recordFailedAttempt(eq(WORK_TENANT), eq(SUBJECT), eq("challenge-1"),
                eq(5))).thenReturn(5);
        when(challengeStore.recordGlobalFailure(eq(SUBJECT), anyInt(), anyLong(), anyLong()))
                .thenReturn(true);

        SensitiveOperationException exception = assertThrows(SensitiveOperationException.class,
                () -> service.verifyKnowledge("challenge-1", "wrong-pass"));

        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_CHALLENGE_EXPIRED,
                exception.getErrorCode());
        verify(auditPublisher).rejected(eq(WORK_TENANT), eq(SUBJECT), eq(CLIENT_ID),
                eq("SQL_WORK_ORDER_EXECUTE"), eq("WO-1"), anyString(), eq("KNOWLEDGE_MAX_ATTEMPTS"));
        verify(auditPublisher).rejected(eq(WORK_TENANT), eq(SUBJECT), eq(CLIENT_ID),
                eq("SQL_WORK_ORDER_EXECUTE"), eq("WO-1"), anyString(), eq("RATE_LIMITED_COOLDOWN"));
    }

    /**
     * 0013 §3.5：账号状态不可用（禁用/无密码哈希）fail-closed 且不计尝试次数。
     */
    @Test
    void verifyKnowledgeRejectsAccountUnavailableWithoutCounting() {
        when(factorService.knowledgeEvidence(any(), anyString())).thenReturn(Optional.empty());
        when(challengeStore.find(eq(WORK_TENANT), eq(SUBJECT), eq("challenge-1")))
                .thenReturn(Optional.of(challenge("TOTP")));
        when(knowledgeVerifier.verify(eq(HOME_TENANT), anyLong(), eq("whatever")))
                .thenReturn(com.github.sparkzxl.oauth.iam.authorization.application.port.StepUpKnowledgeVerifier
                        .KnowledgeVerificationResult.ACCOUNT_UNAVAILABLE);

        SensitiveOperationException exception = assertThrows(SensitiveOperationException.class,
                () -> service.verifyKnowledge("challenge-1", "whatever"));

        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_KNOWLEDGE_INVALID,
                exception.getErrorCode());
        verify(challengeStore, never()).recordFailedAttempt(anyString(), anyString(), anyString(), anyInt());
        verify(challengeStore, never()).recordGlobalFailure(anyString(), anyInt(), anyLong(), anyLong());
    }

    /**
     * 0013 §3.4 一次性语义：已验过重复验、或本挑战不需要知识步，均 INVALID_REQUEST。
     */
    @Test
    void verifyKnowledgeRejectsWhenNotPending() {
        // 默认 setUp：密码会话且新鲜 → 本挑战不需要知识步。
        SensitiveOperationException notRequired = assertThrows(SensitiveOperationException.class,
                () -> service.verifyKnowledge("challenge-1", "password"));
        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_INVALID_REQUEST,
                notRequired.getErrorCode());

        // 已验过：challenge 带 knowledgeVerifiedAt。
        when(factorService.knowledgeEvidence(any(), anyString())).thenReturn(Optional.empty());
        when(challengeStore.find(eq(WORK_TENANT), eq(SUBJECT), eq("challenge-1")))
                .thenReturn(Optional.of(challenge("TOTP").withKnowledgeVerifiedAt(NOW)));
        SensitiveOperationException already = assertThrows(SensitiveOperationException.class,
                () -> service.verifyKnowledge("challenge-1", "password"));
        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_INVALID_REQUEST,
                already.getErrorCode());
        verify(challengeStore, never()).markKnowledgeVerified(anyString(), anyString(), anyString(),
                any(), any());
    }

    /**
     * 0013 §3.4/D9：冷却期短路 knowledge 端点（RATE_LIMITED），与 verifyChallenge 同构出审计。
     */
    @Test
    void verifyKnowledgeShortCircuitsWhenCoolingDown() {
        when(factorService.knowledgeEvidence(any(), anyString())).thenReturn(Optional.empty());
        when(challengeStore.find(eq(WORK_TENANT), eq(SUBJECT), eq("challenge-1")))
                .thenReturn(Optional.of(challenge("TOTP")));
        when(challengeStore.isCoolingDown(eq(SUBJECT))).thenReturn(true);

        SensitiveOperationException exception = assertThrows(SensitiveOperationException.class,
                () -> service.verifyKnowledge("challenge-1", "password"));

        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_RATE_LIMITED,
                exception.getErrorCode());
        verify(auditPublisher).rejected(eq(WORK_TENANT), eq(SUBJECT), eq(CLIENT_ID),
                eq("SQL_WORK_ORDER_EXECUTE"), eq("WO-1"), anyString(), eq("RATE_LIMITED_COOLDOWN"));
        verify(knowledgeVerifier, never()).verify(anyString(), anyLong(), anyString());
    }

    /**
     * 0013 §3.6：验证入口按所选方法重算知识步需求——非密码会话收到 KNOWLEDGE_REQUIRED
     * （不焚挑战、不计次、不出审计、details 携带 SESSION_KNOWLEDGE 原因）；知识步完成后
     * 确认链收到 PASSWORD/KNOWLEDGE 证据替代会话知识证据。
     */
    @Test
    void verifyRequiresKnowledgeForNonPasswordSessionThenCompletesWithKnowledgeEvidence() {
        when(factorService.knowledgeEvidence(any(), anyString())).thenReturn(Optional.empty());
        SensitiveOperationException gate = assertThrows(SensitiveOperationException.class,
                () -> service.verifyChallenge("challenge-1", "TOTP", "123456", null));
        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_KNOWLEDGE_REQUIRED,
                gate.getErrorCode());
        assertEquals("SESSION_KNOWLEDGE", gate.getDetails().get("reason"));
        verify(challengeStore, never()).consume(anyString(), anyString(), anyString());
        verify(auditPublisher, never()).rejected(anyString(), anyString(), anyString(),
                anyString(), anyString(), anyString(), anyString());

        // 知识步通过后：挑战带 knowledgeVerifiedAt → verify 重入成功，确认证据为
        // PASSWORD(KNOWLEDGE, verifiedAt=knowledgeVerifiedAt) + TOTP(POSSESSION)。
        SensitiveOperationChallenge verified =
                challenge("TOTP").withKnowledgeVerifiedAt(NOW.minusSeconds(30));
        when(challengeStore.find(anyString(), anyString(), anyString()))
                .thenReturn(Optional.of(verified));
        when(challengeStore.consume(anyString(), anyString(), anyString()))
                .thenReturn(Optional.of(verified));
        when(factorService.verifyTotp(eq(HOME_TENANT), anyLong(), eq(SUBJECT), eq(CLIENT_ID),
                eq("123456"))).thenReturn(possessionEvidence("TOTP"));
        OperationConfirmationEvidence confirmation = new OperationConfirmationEvidence(
                com.github.sparkzxl.iam.core.context.TenantId.of(HOME_TENANT), SUBJECT,
                "SQL_WORK_ORDER_EXECUTE", "WO-1", "hash", "urn:spark-iam:acr:mfa",
                new LinkedHashSet<>(Collections.singletonList("TOTP")), NOW, NOW.plusSeconds(300),
                "apollo-sensitive-operation-v1");
        when(confirmationAdapter.confirm(any(), any(), any(), any())).thenReturn(confirmation);

        SensitiveOperationChallengeService.SensitiveOperationVerifyView view =
                service.verifyChallenge("challenge-1", "TOTP", "123456", null);

        assertTrue(view.isVerified());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<java.util.List<com.github.sparkzxl.iam.core.assurance.FactorEvidence>> evidence =
                ArgumentCaptor.forClass(java.util.List.class);
        verify(confirmationAdapter).confirm(any(), any(), evidence.capture(), any());
        assertEquals(2, evidence.getValue().size(), "知识步证据替代会话知识证据，无重复");
        com.github.sparkzxl.iam.core.assurance.FactorEvidence knowledge = evidence.getValue().get(0);
        assertEquals("PASSWORD", knowledge.method());
        assertTrue(knowledge.categories()
                .contains(com.github.sparkzxl.iam.core.assurance.FactorCategory.KNOWLEDGE));
        assertEquals(NOW.minusSeconds(30), knowledge.verifiedAt(),
                "锚点来源必须是 knowledgeVerifiedAt");
    }
}
