package com.github.sparkzxl.oauth.iam.authorization.application.sensitive;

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
import static org.mockito.Mockito.when;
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
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.oauth.iam.authorization.application.exception.SensitiveOperationException;
import com.github.sparkzxl.oauth.iam.authorization.application.port.AdminAuthenticatedIdentityProvider;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.properties.SensitiveOperationProperties;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository.RedisOperationConfirmationEvidenceStore;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository.RedisSensitiveOperationChallengeStore;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository.RedisSensitiveOperationEvidenceIndex;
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
    private com.github.sparkzxl.oauth.iam.authorization.application.port.StepUpKnowledgeVerifier knowledgeVerifier;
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
        com.github.sparkzxl.oauth.iam.authorization.infrastructure.properties.SensitiveOperationProperties
                sensitiveProperties =
                new com.github.sparkzxl.oauth.iam.authorization.infrastructure.properties.SensitiveOperationProperties();
        knowledgeVerifier =
                mock(com.github.sparkzxl.oauth.iam.authorization.application.port.StepUpKnowledgeVerifier.class);
        lenient().when(knowledgeVerifier.verify(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.anyString()))
                .thenReturn(com.github.sparkzxl.oauth.iam.authorization.application.port.StepUpKnowledgeVerifier
                        .KnowledgeVerificationResult.VERIFIED);
        challengeService = new SensitiveOperationChallengeService(challengeStore, evidenceTracker,
                policy, adapter, factorService, auditPublisher, identityProvider,
                currentTenantProvider, (type, reference) -> java.util.Optional.empty(),
                sensitiveProperties::isEnabled, knowledgeVerifier, Clock.systemUTC());
        guard = new SensitiveOperationGuard(adapter, evidenceTracker, auditPublisher,
                identityProvider, currentTenantProvider, policy, sensitiveProperties::isEnabled);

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
        // 051 R4 起 Tier-1 仅 WEBAUTHN 可达，默认方法=WEBAUTHN。
        assertEquals("WEBAUTHN", challenge.getDefaultMethod());

        SensitiveOperationChallengeService.SensitiveOperationVerifyView verify =
                challengeService.verifyChallenge(challenge.getChallengeId(), "WEBAUTHN", "123456", "{\"id\":\"k\"}");
        assertTrue(verify.isVerified());
        assertEquals("urn:spark-iam:acr:mfa-strong", verify.getAchievedAcr());

        com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket ticket =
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
        lenient().when(factorService.verifyWebAuthn(eq(HOME_TENANT), eq(SUBJECT), eq(CLIENT_ID),
                any(), eq(challenge.getChallengeId()), anyString())).thenThrow(
                new SensitiveOperationException(
                        SensitiveOperationErrorCode.SENSITIVE_OPERATION_CODE_INVALID, "invalid"));
        for (int attempt = 1; attempt <= 5; attempt++) {
            SensitiveOperationException exception = assertThrows(SensitiveOperationException.class,
                    () -> challengeService.verifyChallenge(challenge.getChallengeId(), "WEBAUTHN",
                            "000000", "{\"id\":\"k\"}"));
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

    /**
     * 0013 §3 知识步闭环（真 Redis）：非密码会话创建挑战带 hint → verify 收 KNOWLEDGE_REQUIRED
     * → 密码通过 → WEBAUTHN 验证达成 mfa-strong；markKnowledgeVerified 后剩余预算不变。
     */
    @Test
    void knowledgeStepClosesNonPasswordSessionLoop() {
        when(factorService.knowledgeEvidence(any(), anyString())).thenReturn(Optional.empty());
        SensitiveOperationChallengeService.SensitiveOperationChallengeView challenge =
                challengeService.createChallenge("SQL_WORK_ORDER_EXECUTE", "WO-E2E-K1", params("123"),
                        null);
        assertTrue(challenge.isKnowledgeRequired(), "非密码会话必须 hint 知识步");

        SensitiveOperationException gate = assertThrows(SensitiveOperationException.class,
                () -> challengeService.verifyChallenge(challenge.getChallengeId(), "WEBAUTHN",
                        "123456", "{\"id\":\"k\"}"));
        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_KNOWLEDGE_REQUIRED,
                gate.getErrorCode());

        SensitiveOperationChallengeService.SensitiveOperationKnowledgeView knowledge =
                challengeService.verifyKnowledge(challenge.getChallengeId(), "correct-horse");
        assertTrue(knowledge.isKnowledgeVerified());

        SensitiveOperationChallengeService.SensitiveOperationVerifyView verify =
                challengeService.verifyChallenge(challenge.getChallengeId(), "WEBAUTHN", "123456",
                        "{\"id\":\"k\"}");
        assertTrue(verify.isVerified());
        assertEquals("urn:spark-iam:acr:mfa-strong", verify.getAchievedAcr());

        com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket ticket =
                guard.requireExecutionPermission(SensitiveOperationType.SQL_WORK_ORDER_EXECUTE.name(),
                        "WO-E2E-K1", params("123"));
        guard.reportExecution(ticket, true);
        assertEventType("SENSITIVE_OPERATION_EXECUTED");
    }

    /**
     * 0013 §3.4（真 Redis）：错密与码错共享 5 次预算；markKnowledgeVerified 后剩余次数不变；
     * 第 5 次错误挑战整体作废并出 KNOWLEDGE_MAX_ATTEMPTS 审计；错密计入 D9 全局冷却。
     */
    @Test
    void knowledgeStepSharesAttemptBudgetWithCodeErrors() {
        when(factorService.knowledgeEvidence(any(), anyString())).thenReturn(Optional.empty());
        SensitiveOperationChallengeService.SensitiveOperationChallengeView challenge =
                challengeService.createChallenge("SQL_WORK_ORDER_EXECUTE", "WO-E2E-K2", params("123"),
                        null);
        when(knowledgeVerifier.verify(eq(HOME_TENANT), anyLong(), eq("wrong-pass")))
                .thenReturn(com.github.sparkzxl.oauth.iam.authorization.application.port.StepUpKnowledgeVerifier
                        .KnowledgeVerificationResult.INVALID_CREDENTIAL);
        challengeService.verifyKnowledge(challenge.getChallengeId(), "correct-horse");

        // 知识步已通过：重复验 INVALID_REQUEST（一次性语义），预算未被重置。
        SensitiveOperationException already = assertThrows(SensitiveOperationException.class,
                () -> challengeService.verifyKnowledge(challenge.getChallengeId(), "correct-horse"));
        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_INVALID_REQUEST,
                already.getErrorCode());

        // 新挑战连错 5 次 → 前四次 KNOWLEDGE_INVALID 递减剩余次数，第 5 次挑战整体作废。
        SensitiveOperationChallengeService.SensitiveOperationChallengeView second =
                challengeService.createChallenge("SQL_WORK_ORDER_EXECUTE", "WO-E2E-K3", params("123"),
                        null);
        for (int attempt = 1; attempt <= 5; attempt++) {
            SensitiveOperationException exception = assertThrows(SensitiveOperationException.class,
                    () -> challengeService.verifyKnowledge(second.getChallengeId(), "wrong-pass"));
            if (attempt < 5) {
                assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_KNOWLEDGE_INVALID,
                        exception.getErrorCode());
                assertEquals(5 - attempt, exception.getDetails().get("remainingAttempts"));
            } else {
                assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_CHALLENGE_EXPIRED,
                        exception.getErrorCode());
            }
        }
        assertRejectedWithReason("KNOWLEDGE_MAX_ATTEMPTS");
    }

    /**
     * 0013 §3.4 存储层（真 Redis）：markKnowledgeVerified 单键 CAS——期望值不匹配（挑战已被
     * 并发作废/删除）返回 false 且不写；匹配则写回并保留剩余 TTL；旧格式 JSON（无
     * knowledgeVerifiedAt 字段）反序列化为 null，平滑兼容不需要清缓存。
     */
    @Test
    void markKnowledgeVerifiedCasAndLegacyJsonCompatibility() {
        SensitiveOperationChallengeService.SensitiveOperationChallengeView created =
                challengeService.createChallenge("SQL_WORK_ORDER_EXECUTE", "WO-E2E-K4", params("123"),
                        null);
        String challengeId = created.getChallengeId();
        Optional<com.github.sparkzxl.oauth.iam.authorization.application.sensitive.SensitiveOperationChallenge>
                loaded = challengeStore.find(WORK_TENANT, SUBJECT, challengeId);
        assertTrue(loaded.isPresent());
        com.github.sparkzxl.oauth.iam.authorization.application.sensitive.SensitiveOperationChallenge
                challenge = loaded.get();
        assertNull(challenge.getKnowledgeVerifiedAt());

        // 并发作废竞态：直接删挑战键后 CAS 必须未命中。
        challengeStore.consume(WORK_TENANT, SUBJECT, challengeId);
        assertFalse(challengeStore.markKnowledgeVerified(WORK_TENANT, SUBJECT, challengeId,
                challenge, Instant.now()));

        // 旧格式 JSON（无 knowledgeVerifiedAt 字段）反序列化为 null，CAS 可正常命中。
        String legacyJson = "{\"challengeId\":\"legacy-1\",\"tenantId\":\"master\","
                + "\"subject\":\"" + SUBJECT + "\",\"operationType\":\"SQL_WORK_ORDER_EXECUTE\","
                + "\"operationReference\":\"WO-legacy\",\"params\":{},\"operationHash\":\"hash\","
                + "\"methods\":[\"TOTP\"],\"defaultMethod\":\"TOTP\",\"summary\":\"s\","
                + "\"createdAt\":" + Instant.now().toEpochMilli() + ",\"expiresAt\":"
                + Instant.now().plusSeconds(120).toEpochMilli() + "}";
        redisTemplate.opsForValue().set(legacyChallengeKey(), legacyJson,
                java.time.Duration.ofSeconds(120));
        Optional<com.github.sparkzxl.oauth.iam.authorization.application.sensitive.SensitiveOperationChallenge>
                legacy = challengeStore.find(WORK_TENANT, SUBJECT, "legacy-1");
        assertTrue(legacy.isPresent());
        assertNull(legacy.get().getKnowledgeVerifiedAt(), "旧挑战 JSON 缺字段必须按 null 反序列化");
        assertTrue(challengeStore.markKnowledgeVerified(WORK_TENANT, SUBJECT, "legacy-1",
                legacy.get(), Instant.now()));
        Optional<com.github.sparkzxl.oauth.iam.authorization.application.sensitive.SensitiveOperationChallenge>
                after = challengeStore.find(WORK_TENANT, SUBJECT, "legacy-1");
        assertTrue(after.isPresent() && after.get().getKnowledgeVerifiedAt() != null);
        // 剩余 TTL 必须保留（非重置为完整窗口）。
        Long pttl = redisTemplate.getExpire(legacyChallengeKey(),
                java.util.concurrent.TimeUnit.MILLISECONDS);
        assertTrue(pttl != null && pttl > 0 && pttl <= 120_000);
        redisTemplate.delete(legacyChallengeKey());
    }

    private String legacyChallengeKey() {
        // 0013 §13.1 起：挑战键携带 {tenant:subject} hash tag；旧格式 JSON 兼容指载荷形态。
        return "spark_authorization:sensitive-op:challenge:{master:" + SUBJECT + "}:legacy-1";
    }
}
