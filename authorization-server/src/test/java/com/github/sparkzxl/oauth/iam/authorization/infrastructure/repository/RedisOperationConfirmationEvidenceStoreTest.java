package com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.server.operation.OperationConfirmationEvidence;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.RedisSystemException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RedisOperationConfirmationEvidenceStoreTest {

    private static final Instant NOW = Instant.parse("2026-11-08T00:00:00Z");

    private final StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final RedisOperationConfirmationEvidenceStore store =
            new RedisOperationConfirmationEvidenceStore(redisTemplate, objectMapper,
                    java.time.Clock.fixed(Instant.parse("2026-11-08T00:00:00Z"), java.time.ZoneOffset.UTC));

    @BeforeEach
    void setUp() {
        org.mockito.Mockito.reset(redisTemplate);
    }

    @Test
    void matchingEvidenceIsReturnedAfterAtomicConsume() {
        OperationConfirmationEvidence evidence = evidence();
        when(redisTemplate.execute(any(DefaultRedisScript.class), any(java.util.List.class), any(Object.class),
                any(Object.class), any(Object.class), any(Object.class), any(Object.class),
                any(Object.class))).thenReturn(serialize(evidence));

        java.util.Optional<OperationConfirmationEvidence> consumed = store.consume(TenantId.of("tenant-a"), "user-1",
                "SQL_WORK_ORDER_EXECUTE", "operation-1", "hash-1", NOW);

        assertThat(consumed).get().usingRecursiveComparison().isEqualTo(evidence);
    }

    @Test
    void wrongBindingCannotConsumeEvidence() {
        when(redisTemplate.execute(any(DefaultRedisScript.class), any(java.util.List.class), any(Object.class),
                any(Object.class), any(Object.class), any(Object.class), any(Object.class),
                any(Object.class))).thenReturn(null);

        java.util.Optional<OperationConfirmationEvidence> consumed = store.consume(TenantId.of("tenant-a"), "attacker",
                "SQL_WORK_ORDER_EXECUTE", "operation-1", "hash-1", NOW);

        assertThat(consumed).isEmpty();
        assertScriptValidatesAllBindingsBeforeDelete();
    }

    @Test
    void corruptEvidenceIsDistinguishedFromMissingEvidence() {
        when(redisTemplate.execute(any(DefaultRedisScript.class), any(java.util.List.class), any(Object.class),
                any(Object.class), any(Object.class), any(Object.class), any(Object.class),
                any(Object.class))).thenThrow(new RedisSystemException("EVIDENCE_CORRUPT",
                new IllegalStateException("EVIDENCE_CORRUPT")));

        assertThatThrownBy(() -> store.consume(TenantId.of("tenant-a"), "user-1",
                "SQL_WORK_ORDER_EXECUTE", "operation-1", "hash-1", NOW))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("corrupt");
    }

    @Test
    void infrastructureFailureIsNotTranslatedToMissingEvidence() {
        when(redisTemplate.execute(any(DefaultRedisScript.class), any(java.util.List.class), any(Object.class),
                any(Object.class), any(Object.class), any(Object.class), any(Object.class),
                any(Object.class))).thenThrow(new IllegalStateException("connection unavailable"));

        assertThatThrownBy(() -> store.consume(TenantId.of("tenant-a"), "user-1",
                "SQL_WORK_ORDER_EXECUTE", "operation-1", "hash-1", NOW))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("unable to atomically consume")
                .hasRootCauseMessage("connection unavailable");
    }

    private void assertScriptValidatesAllBindingsBeforeDelete() {
        String script = captureScriptText();
        int bindingCheck = script.indexOf("evidence.tenantId ~= ARGV[1]");
        int delete = script.indexOf("redis.call('DEL'");
        assertThat(bindingCheck).isPositive();
        assertThat(delete).isGreaterThan(bindingCheck);
        assertThat(script).contains("evidence.subject ~= ARGV[2]");
        assertThat(script).contains("evidence.operationType ~= ARGV[3]");
        assertThat(script).contains("evidence.operationReference ~= ARGV[4]");
        assertThat(script).contains("evidence.operationHash ~= ARGV[5]");
        assertThat(script).contains("tonumber(evidence.expiresAt) <= tonumber(ARGV[6])");
    }

    private String captureScriptText() {
        org.mockito.ArgumentCaptor<DefaultRedisScript<String>> script =
                org.mockito.ArgumentCaptor.forClass((Class) DefaultRedisScript.class);
        org.mockito.ArgumentCaptor<List<String>> keys =
                org.mockito.ArgumentCaptor.forClass((Class) List.class);
        when(redisTemplate.execute(script.capture(), keys.capture(), any(Object.class),
                any(Object.class), any(Object.class), any(Object.class), any(Object.class),
                any(Object.class))).thenReturn(null);
        store.consume(TenantId.of("tenant-a"), "user-1", "SQL_WORK_ORDER_EXECUTE",
                "operation-1", "hash-1", NOW);
        return script.getValue().getScriptAsString();
    }

    private OperationConfirmationEvidence evidence() {
        return new OperationConfirmationEvidence(TenantId.of("tenant-a"), "user-1",
                "SQL_WORK_ORDER_EXECUTE", "operation-1", "hash-1", "urn:spark-iam:acr:mfa-strong",
                Collections.singleton("WEBAUTHN"), NOW.minusSeconds(30), NOW.plusSeconds(300),
                "policy-v1");
    }

    private String serialize(OperationConfirmationEvidence evidence) {
        try {
            java.util.Map<String, Object> payload = new java.util.LinkedHashMap<>();
            payload.put("tenantId", "tenant-a");
            payload.put("subject", "user-1");
            payload.put("operationType", "SQL_WORK_ORDER_EXECUTE");
            payload.put("operationReference", "operation-1");
            payload.put("operationHash", "hash-1");
            payload.put("achievedAcr", "urn:spark-iam:acr:mfa-strong");
            payload.put("amr", Collections.singletonList("WEBAUTHN"));
            payload.put("confirmedAt", evidence.confirmedAt().toEpochMilli());
            payload.put("expiresAt", evidence.expiresAt().toEpochMilli());
            payload.put("policyVersion", "policy-v1");
            return new ObjectMapper().writeValueAsString(payload);
        } catch (Exception failure) {
            throw new IllegalStateException(failure);
        }
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "IAM_REAL_REDIS_HOST", matches = ".+")
    void realRedisDoesNotDeleteEvidenceOnWrongBinding() {
        org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory connectionFactory =
                new org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory(
                        System.getenv("IAM_REAL_REDIS_HOST"), redisPort());
        connectionFactory.afterPropertiesSet();
        StringRedisTemplate redis = new StringRedisTemplate(connectionFactory);
        redis.afterPropertiesSet();
        try {
            RedisOperationConfirmationEvidenceStore realStore =
                    new RedisOperationConfirmationEvidenceStore(redis, objectMapper,
                            java.time.Clock.fixed(NOW, java.time.ZoneOffset.UTC));
            realStore.save(evidence());

            assertThat(realStore.consume(TenantId.of("tenant-a"), "attacker",
                    "SQL_WORK_ORDER_EXECUTE", "operation-1", "hash-1", NOW)).isEmpty();
            assertThat(realStore.consume(TenantId.of("tenant-a"), "user-1",
                    "SQL_WORK_ORDER_EXECUTE", "operation-1", "hash-1", NOW)).isPresent();
        } finally {
            connectionFactory.destroy();
        }
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "IAM_REAL_REDIS_HOST", matches = ".+")
    void realRedisFailsClosedOnCorruptEvidence() {
        org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory connectionFactory =
                new org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory(
                        System.getenv("IAM_REAL_REDIS_HOST"), redisPort());
        connectionFactory.afterPropertiesSet();
        StringRedisTemplate redis = new StringRedisTemplate(connectionFactory);
        redis.afterPropertiesSet();
        try {
            RedisOperationConfirmationEvidenceStore realStore =
                    new RedisOperationConfirmationEvidenceStore(redis, objectMapper,
                            java.time.Clock.fixed(NOW, java.time.ZoneOffset.UTC));
            realStore.save(evidence());
            redis.opsForValue().set(keyOf("operation-1"), "not-json");

            assertThatThrownBy(() -> realStore.consume(TenantId.of("tenant-a"), "user-1",
                    "SQL_WORK_ORDER_EXECUTE", "operation-1", "hash-1", NOW))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("corrupt");
        } finally {
            connectionFactory.destroy();
        }
    }

    private static int redisPort() {
        String value = System.getenv("IAM_REAL_REDIS_PORT");
        return value == null || value.trim().isEmpty() ? 6379 : Integer.parseInt(value);
    }

    private static String keyOf(String operationReference) {
        return com.github.sparkzxl.oauth.sharedkernel.oauth.OauthConstant.AUTHORIZATION_CACHE_PREFIX
                + "sensitive-operation-evidence:"
                + hex(sha256(operationReference));
    }

    private static byte[] sha256(String value) {
        try {
            return java.security.MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (java.security.NoSuchAlgorithmException failure) {
            throw new IllegalStateException(failure);
        }
    }

    private static String hex(byte[] digest) {
        StringBuilder value = new StringBuilder(digest.length * 2);
        for (byte item : digest) {
            value.append(String.format("%02x", item));
        }
        return value.toString();
    }
}
