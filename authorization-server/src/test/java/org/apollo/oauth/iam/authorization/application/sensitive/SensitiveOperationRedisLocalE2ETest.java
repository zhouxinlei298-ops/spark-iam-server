package org.apollo.oauth.iam.authorization.application.sensitive;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;

import com.github.sparkzxl.iam.authentication.VerificationMethodHandler;
import com.github.sparkzxl.iam.authentication.VerificationMethodRegistry;
import com.github.sparkzxl.iam.core.audit.IamAuditEvent;
import com.github.sparkzxl.iam.core.audit.IamAuditEventPublisher;
import com.github.sparkzxl.iam.core.assurance.FactorCategory;
import com.github.sparkzxl.iam.core.assurance.FactorEvidence;
import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.apollo.oauth.administration.shared.application.port.CurrentTenantProvider;
import org.apollo.oauth.iam.authorization.application.exception.SensitiveOperationException;
import org.apollo.oauth.iam.authorization.application.port.AdminAuthenticatedIdentityProvider;
import org.apollo.oauth.iam.authorization.infrastructure.properties.SensitiveOperationProperties;
import org.apollo.oauth.iam.authorization.infrastructure.repository.RedisOperationConfirmationEvidenceStore;
import org.apollo.oauth.iam.authorization.infrastructure.repository.RedisSensitiveOperationChallengeStore;
import org.apollo.oauth.iam.authorization.infrastructure.repository.RedisSensitiveOperationEvidenceIndex;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * 敏感操作步进闭环真实 Redis 集成测试（051 方案 M1 验收）。
 *
 * <p>显式开启（{@code SPARK_SENSITIVE_OPERATION_REDIS_E2E=true}），连接本机真实 Redis
 * （默认 localhost:6379 db4）：挑战 Lua 作旧+建新、尝试计次、证据 GET+DEL 原子消费、
 * 状态标记与主体级作废全部走生产语义。因子校验与身份端口使用受控桩，
 * 不提供任何绕过路径。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
@EnabledIfEnvironmentVariable(named = "SPARK_SENSITIVE_OPERATION_REDIS_E2E", matches = "true")
class SensitiveOperationRedisLocalE2ETest {

    private static final String HOST = System.getenv().getOrDefault("SPARK_E2E_REDIS_HOST", "localhost");
    private static final int PORT = Integer.parseInt(
            System.getenv().getOrDefault("SPARK_E2E_REDIS_PORT", "6379"));
    private static final int DATABASE = Integer.parseInt(
            System.getenv().getOrDefault("SPARK_E2E_REDIS_DATABASE", "4"));

    private static final String SUBJECT = "990042";
    private static final String HOME_TENANT = "master";
    private static final String WORK_TENANT = "master";
    private static final String CLIENT_ID = "master";

    private static final String PASSWORD = System.getenv("SPARK_E2E_REDIS_PASSWORD");

    private static LettuceConnectionFactory connectionFactory;
    private static StringRedisTemplate redisTemplate;
    private static List<IamAuditEvent> auditEvents;

    private SensitiveOperationChallengeService challengeService;
    private SensitiveOperationGuard guard;
    private SensitiveOperationFactorService factorService;
    private SensitiveOperationChallengeStore challengeStore;
    private SensitiveOperationEvidenceTracker evidenceTracker;
    private SensitiveOperationProperties properties;

    @BeforeAll
    static void connect() {
        RedisStandaloneConfiguration configuration = new RedisStandaloneConfiguration(HOST, PORT);
        configuration.setDatabase(DATABASE);
        if (PASSWORD != null && !PASSWORD.isEmpty()) {
            configuration.setPassword(PASSWORD);
        }
        connectionFactory = new LettuceConnectionFactory(configuration);
        connectionFactory.afterPropertiesSet();
        redisTemplate = new StringRedisTemplate(connectionFactory);
        redisTemplate.afterPropertiesSet();
        cleanupKeys();
    }

    @AfterAll
    static void close() {
        cleanupKeys();
        if (connectionFactory != null) {
            connectionFactory.destroy();
        }
    }

    private static void cleanupKeys() {
        Set<String> keys = redisTemplate.keys(
                "spark_authorization:sensitive-op:*" + SUBJECT + "*");
        if (keys != null) {
            redisTemplate.delete(keys);
        }
    }

    @AfterEach
    void cleanupSubject() {
        cleanupKeys();
    }

    @BeforeEach
    void wire() {
        ObjectMapper objectMapper = new ObjectMapper();
        challengeStore = new RedisSensitiveOperationChallengeStore(redisTemplate, objectMapper);
        evidenceTracker = new RedisSensitiveOperationEvidenceIndex(redisTemplate);
        RedisOperationConfirmationEvidenceStore evidenceStore =
                new RedisOperationConfirmationEvidenceStore(redisTemplate, objectMapper);
        VerificationMethodRegistry registry = new VerificationMethodRegistry(
                java.util.Arrays.asList(
                        stubHandler(com.github.sparkzxl.iam.authentication.VerificationMethod.TOTP),
                        stubHandler(com.github.sparkzxl.iam.authentication.VerificationMethod.WEBAUTHN)));
        ApolloSensitiveOperationPolicy policy = new ApolloSensitiveOperationPolicy(registry);
        com.github.sparkzxl.iam.server.operation.SensitiveOperationConfirmationService confirmationService =
                new com.github.sparkzxl.iam.server.operation.SensitiveOperationConfirmationService(policy, evidenceStore,
                        new com.github.sparkzxl.iam.server.assurance.AcrSatisfactionPolicy(),
                        Clock.systemUTC());
        // 与生产装配一致：无宿主风控时放行步进确认，异常仍被 fail-closed 包装器收敛。
        com.github.sparkzxl.iam.server.adaptive.AdaptiveAuthenticationPolicy defaultAllow = request ->
                com.github.sparkzxl.iam.server.adaptive.AdaptiveAuthenticationDecision.builder(
                                com.github.sparkzxl.iam.server.adaptive.AdaptiveAuthenticationDecision.Decision.ALLOW,
                                "apollo-adaptive-fail-closed-v1")
                        .finalAcr(request.requiredAcr())
                        .build();
        ApolloSensitiveOperationConfirmationAdapter adapter =
                new ApolloSensitiveOperationConfirmationAdapter(
                        new com.github.sparkzxl.iam.server.adaptive.FailClosedAdaptiveAuthenticationPolicy(
                                defaultAllow, "apollo-adaptive-fail-closed-v1"),
                        confirmationService, evidenceStore);
        auditEvents = new ArrayList<>();
        SensitiveOperationAuditPublisher auditPublisher = new SensitiveOperationAuditPublisher(
                new IamAuditEventPublisher() {
                    @Override
                    public void publish(IamAuditEvent event) {
                        auditEvents.add(event);
                    }
                });
        factorService = mock(SensitiveOperationFactorService.class);
        AdminAuthenticatedIdentityProvider identityProvider =
                mock(AdminAuthenticatedIdentityProvider.class);
        lenient().when(identityProvider.requiredIdentity()).thenReturn(identity());
        lenient().when(identityProvider.requiredClientId()).thenReturn(CLIENT_ID);
        CurrentTenantProvider currentTenantProvider = mock(CurrentTenantProvider.class);
        lenient().when(currentTenantProvider.currentTenantId()).thenReturn(WORK_TENANT);
        challengeService = new SensitiveOperationChallengeService(challengeStore, evidenceTracker,
                policy, adapter, factorService, auditPublisher, identityProvider,
                currentTenantProvider, Clock.systemUTC());
        properties = new SensitiveOperationProperties();
        properties.setEnforce(true);
        guard = new SensitiveOperationGuard(adapter, evidenceTracker, auditPublisher,
                identityProvider, currentTenantProvider, properties::isEnforce);

        lenient().when(factorService.availablePossessionMethods(eq(HOME_TENANT), anyLong()))
                .thenReturn(new LinkedHashSet<>(java.util.Arrays.asList("TOTP", "WEBAUTHN")));
        lenient().when(factorService.beginWebAuthn(anyString(), anyString(), anyString(), any(), anyString()))
                .thenReturn(java.util.Collections.singletonMap("options", java.util.Collections.emptyMap()));
        lenient().when(factorService.verifyWebAuthn(anyString(), anyString(), anyString(), any(), anyString(), anyString()))
                .thenAnswer(invocation -> new FactorEvidence(SUBJECT, HOME_TENANT, CLIENT_ID, "WEBAUTHN",
                        new LinkedHashSet<>(java.util.Arrays.asList(FactorCategory.POSSESSION,
                                FactorCategory.INHERENCE)), true, Instant.now()));
        lenient().when(factorService.knowledgeEvidence(any(), anyString())).thenReturn(
                Optional.of(new FactorEvidence(SUBJECT, HOME_TENANT, CLIENT_ID, "PASSWORD",
                        Collections.singleton(FactorCategory.KNOWLEDGE), false, Instant.now())));
        lenient().when(factorService.verifyTotp(eq(HOME_TENANT), anyLong(), eq(SUBJECT),
                eq(CLIENT_ID), anyString())).thenAnswer(invocation -> new FactorEvidence(SUBJECT,
                HOME_TENANT, CLIENT_ID, "TOTP", Collections.singleton(FactorCategory.POSSESSION),
                false, Instant.now()));
    }

    /**
     * 最小方法处理器桩：只提供 TOTP 描述符供注册表登记。
     */
    private static VerificationMethodHandler stubHandler(
            com.github.sparkzxl.iam.authentication.VerificationMethod method) {
        return new VerificationMethodHandler() {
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

    private static AuthenticatedIdentity identity() {
        return new AuthenticatedIdentity(
                new IdentityPrincipal(SUBJECT, "e2e-admin", "E2E Admin", null, HOME_TENANT,
                        Collections.singletonMap("amr", Collections.singletonList("pwd"))),
                Collections.emptySet(), Instant.now(), Collections.emptyMap());
    }

    private static Map<String, String> params(String id) {
        Map<String, String> params = new HashMap<>();
        params.put("id", id);
        return params;
    }

    @Test
    void happyPathCreatesVerifiesConsumesOnce() {
        SensitiveOperationChallengeService.SensitiveOperationChallengeView challenge =
                challengeService.createChallenge("SQL_WORK_ORDER_EXECUTE", "WO-E2E-1", params("123"),
                        null);
        assertNotNull(challenge.getChallengeId());
        assertEquals("TOTP", challenge.getDefaultMethod());

        SensitiveOperationChallengeService.SensitiveOperationVerifyView verify =
                challengeService.verifyChallenge(challenge.getChallengeId(), "WEBAUTHN", "123456", "{\"id\":\"k\"}");
        assertTrue(verify.isVerified());
        assertEquals("urn:spark-iam:acr:mfa-strong", verify.getAchievedAcr());

        org.apollo.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket ticket =
                guard.requireExecutionPermission(SensitiveOperationType.SQL_WORK_ORDER_EXECUTE.name(),
                        "WO-E2E-1", params("123"));
        guard.reportExecution(ticket, true);

        // T4 双开/重放：第二次执行证据已消费，403 + EVIDENCE_CONSUMED。
        SensitiveOperationException replay = assertThrows(SensitiveOperationException.class,
                () -> guard.requireExecutionPermission(SensitiveOperationType.SQL_WORK_ORDER_EXECUTE.name(),
                        "WO-E2E-1", params("123")));
        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_REQUIRED, replay.getErrorCode());

        // T2 同 challengeId 再验：410（挑战即焚）。
        SensitiveOperationException reverify = assertThrows(SensitiveOperationException.class,
                () -> challengeService.verifyChallenge(challenge.getChallengeId(), "WEBAUTHN", "123456", "{\"id\":\"k\"}"));
        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_CHALLENGE_EXPIRED,
                reverify.getErrorCode());

        assertEventType("SENSITIVE_OPERATION_CHALLENGE_CREATED");
        assertEventType("SENSITIVE_OPERATION_VERIFIED");
        assertEventType("SENSITIVE_OPERATION_EXECUTED");
        assertRejectedWithReason("EVIDENCE_CONSUMED");
    }

    @Test
    void directApiCallWithoutEvidenceIsRejected() {
        SensitiveOperationException missing = assertThrows(SensitiveOperationException.class,
                () -> guard.requireExecutionPermission(SensitiveOperationType.SQL_WORK_ORDER_EXECUTE.name(),
                        "WO-E2E-2", params("123")));
        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_REQUIRED, missing.getErrorCode());
        assertRejectedWithReason("EVIDENCE_MISSING");
    }

    @Test
    void tamperedParamsAreRejectedAsHashMismatchAfterVerification() {
        SensitiveOperationChallengeService.SensitiveOperationChallengeView challenge =
                challengeService.createChallenge("SQL_WORK_ORDER_EXECUTE", "WO-E2E-3", params("123"), null);
        SensitiveOperationChallengeService.SensitiveOperationVerifyView verify =
                challengeService.verifyChallenge(challenge.getChallengeId(), "WEBAUTHN", "123456",
                        "{\"id\":\"k\"}");
        assertTrue(verify.isVerified());
        // 改参数重放：换掉 id → hash 失配，证据被框架 GET+DEL 销毁 → 403 HASH_MISMATCH。
        SensitiveOperationException mismatch = assertThrows(SensitiveOperationException.class,
                () -> guard.requireExecutionPermission(SensitiveOperationType.SQL_WORK_ORDER_EXECUTE.name(),
                        "WO-E2E-3", params("456")));
        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_REQUIRED, mismatch.getErrorCode());
        assertRejectedWithReason("HASH_MISMATCH");
    }

    @Test
    void fiveWrongAttemptsExpireTheChallenge() {
        SensitiveOperationChallengeService.SensitiveOperationChallengeView challenge =
                challengeService.createChallenge("SQL_WORK_ORDER_EXECUTE", "WO-E2E-4", params("123"),
                        null);
        lenient().when(factorService.verifyTotp(eq(HOME_TENANT), anyLong(), eq(SUBJECT),
                eq(CLIENT_ID), eq("000000"))).thenThrow(new SensitiveOperationException(
                SensitiveOperationErrorCode.SENSITIVE_OPERATION_CODE_INVALID, "invalid"));
        for (int attempt = 1; attempt <= 5; attempt++) {
            SensitiveOperationException exception = assertThrows(SensitiveOperationException.class,
                    () -> challengeService.verifyChallenge(challenge.getChallengeId(), "TOTP",
                            "000000", null));
            if (attempt < 5) {
                assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_CODE_INVALID,
                        exception.getErrorCode());
                assertEquals(5 - attempt, exception.getDetails().get("remainingAttempts"));
            } else {
                assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_CHALLENGE_EXPIRED,
                        exception.getErrorCode());
            }
        }
        assertRejectedWithReason("CODE_INVALID_MAX_ATTEMPTS");
    }

    @Test
    void recreateSupersedesTheActiveChallengeAtomically() {
        SensitiveOperationChallengeService.SensitiveOperationChallengeView first =
                challengeService.createChallenge("SQL_WORK_ORDER_EXECUTE", "WO-E2E-5", params("123"),
                        null);
        SensitiveOperationChallengeService.SensitiveOperationChallengeView second =
                challengeService.createChallenge("SQL_WORK_ORDER_EXECUTE", "WO-E2E-5", params("123"),
                        null);
        // T1 双击/重复创建：同引用活跃挑战唯一，旧挑战被作废。
        assertFalse(challengeStore.find(WORK_TENANT, SUBJECT, first.getChallengeId()).isPresent());
        assertTrue(challengeStore.find(WORK_TENANT, SUBJECT, second.getChallengeId()).isPresent());
        // 旧挑战验证必须失效。
        SensitiveOperationException stale = assertThrows(SensitiveOperationException.class,
                () -> challengeService.verifyChallenge(first.getChallengeId(), null, "123456", null));
        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_CHALLENGE_EXPIRED,
                stale.getErrorCode());
    }

    @Test
    void contextInvalidationWipesChallengesAndEvidence() {
        SensitiveOperationChallengeService.SensitiveOperationChallengeView challenge =
                challengeService.createChallenge("SQL_WORK_ORDER_EXECUTE", "WO-E2E-6", params("123"),
                        null);
        challengeService.verifyChallenge(challenge.getChallengeId(), "WEBAUTHN", "123456", "{\"id\":\"k\"}");
        challengeStore.invalidateForSubject(SUBJECT);
        evidenceTracker.invalidateForSubject(SUBJECT);
        // B7：作废后直打 API 必须被拒（证据被清）。
        SensitiveOperationException missing = assertThrows(SensitiveOperationException.class,
                () -> guard.requireExecutionPermission(SensitiveOperationType.SQL_WORK_ORDER_EXECUTE.name(),
                        "WO-E2E-6", params("123")));
        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_REQUIRED, missing.getErrorCode());
        // 挑战也被清。
        assertFalse(challengeStore.find(WORK_TENANT, SUBJECT, challenge.getChallengeId()).isPresent());
    }

    @Test
    void auditOnlyModeAllowsExecutionWithoutEvidenceAndWarns() {
        properties.setEnforce(false);
        org.apollo.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket ticket =
                guard.requireExecutionPermission(SensitiveOperationType.SQL_WORK_ORDER_EXECUTE.name(),
                        "WO-E2E-7", params("123"));
        assertNotNull(ticket);
        assertTrue(ticket.isAuditOnlyMissingEvidence());
        guard.reportExecution(ticket, true);
        assertEventType("SENSITIVE_OPERATION_REJECTED");
        assertEventType("SENSITIVE_OPERATION_EXECUTED");
        boolean auditOnlyRejected = auditEvents.stream()
                .anyMatch(event -> "SENSITIVE_OPERATION_REJECTED".equals(event.type().name())
                        && "AUDIT_ONLY".equals(event.attributes()
                        .get(com.github.sparkzxl.iam.core.audit.IamAuditAttribute.POLICY_DECISION)));
        assertTrue(auditOnlyRejected, "audit-only rejection must carry POLICY_DECISION=AUDIT_ONLY");
    }

    private String findChallengeId() {
        // 集成测试辅助：同主体活跃挑战唯一，取 subject-challenges 集合内当前活跃挑战。
        Set<String> keys = redisTemplate.opsForSet()
                .members("spark_authorization:sensitive-op:subject-challenges:" + SUBJECT);
        assertNotNull(keys);
        assertEquals(1, keys.size());
        String challengeKey = keys.iterator().next();
        return challengeKey.substring(challengeKey.lastIndexOf(':') + 1);
    }

    private void assertEventType(String typeName) {
        assertTrue(auditEvents.stream().anyMatch(event -> typeName.equals(event.type().name())),
                "expected audit event " + typeName + " in " + auditEvents.stream()
                        .map(event -> event.type().name()).collect(java.util.stream.Collectors.toList()));
    }

    private void assertRejectedWithReason(String reason) {
        assertTrue(auditEvents.stream().anyMatch(event ->
                        "SENSITIVE_OPERATION_REJECTED".equals(event.type().name())
                                && reason.equals(event.attributes()
                                .get(com.github.sparkzxl.iam.core.audit.IamAuditAttribute.REASON_CODE))),
                "expected REJECTED with reason " + reason);
    }
}
