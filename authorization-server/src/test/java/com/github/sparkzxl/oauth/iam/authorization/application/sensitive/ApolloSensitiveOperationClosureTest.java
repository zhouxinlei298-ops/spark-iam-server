package com.github.sparkzxl.oauth.iam.authorization.application.sensitive;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.cache.redis.RedisOps;
import com.github.sparkzxl.iam.authentication.VerificationMethod;
import com.github.sparkzxl.iam.authentication.VerificationMethodDescriptor;
import com.github.sparkzxl.iam.authentication.VerificationMethodHandler;
import com.github.sparkzxl.iam.authentication.VerificationMethodRegistry;
import com.github.sparkzxl.iam.core.assurance.FactorCategory;
import com.github.sparkzxl.iam.core.assurance.FactorEvidence;
import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.server.adaptive.AdaptiveAuthenticationDecision;
import com.github.sparkzxl.iam.server.adaptive.AdaptiveAuthenticationRequest;
import com.github.sparkzxl.iam.server.adaptive.FailClosedAdaptiveAuthenticationPolicy;
import com.github.sparkzxl.iam.server.assurance.AcrLevel;
import com.github.sparkzxl.iam.server.assurance.AcrSatisfactionPolicy;
import com.github.sparkzxl.iam.server.operation.OperationConfirmationEvidence;
import com.github.sparkzxl.iam.server.operation.SensitiveOperation;
import com.github.sparkzxl.iam.server.operation.SensitiveOperationConfirmationService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Collections;
import java.util.Optional;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.config.ApolloSensitiveOperationConfiguration;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository.RedisOperationConfirmationEvidenceStore;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * ApolloSensitiveOperationClosure测试。
 *
 * @author zhouxinlei
 * @since 2026-10-05
 */
class ApolloSensitiveOperationClosureTest {

    private static final Instant NOW = Instant.parse("2026-10-05T01:00:00Z");

    @Test
    void adapterConfirmsOnlyWhenAdaptivePolicyAllowsAndMethodsAreReachable() {
        OperationConfirmationEvidence evidence = adapter(request -> AdaptiveAuthenticationDecision.builder(
                        AdaptiveAuthenticationDecision.Decision.ALLOW, "risk-v1")
                .finalAcr(AcrLevel.MFA_STRONG).build())
                .confirm(operation(), identity(), evidence(), adaptiveRequest());
        assertEquals("tenant-a", evidence.tenantId().value());
        assertEquals("user-1", evidence.subject());
        assertTrue(evidence.expiresAt().isAfter(evidence.confirmedAt()));
    }

    @Test
    void sensitiveOperationConfigurationAssemblesWithoutSelfReferencingAdaptivePolicy() {
        new ApplicationContextRunner()
                .withPropertyValues("spark-iam.enabled=true")
                .withUserConfiguration(ApolloSensitiveOperationConfiguration.class,
                        SensitiveOperationTestDependencies.class)
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    assertNotNull(context.getBean(ApolloSensitiveOperationConfirmationAdapter.class));
                    assertNotNull(context.getBean(SensitiveOperationConfirmationService.class));
                    // 0013 §4：总开关端口随装配提供，默认 fail-closed（enabled=true）。
                    assertNotNull(context.getBean(
                            com.github.sparkzxl.oauth.iam.authorization.application.port.SensitiveOperationSwitchPort.class));
                    assertTrue(context.getBean(
                                    com.github.sparkzxl.oauth.iam.authorization.application.port.SensitiveOperationSwitchPort.class)
                            .enabled());
                });
    }

    @Test
    void adapterFailsClosedForDenyPolicyAndUnreachableMethod() {
        ApolloSensitiveOperationConfirmationAdapter denied = adapter(request -> AdaptiveAuthenticationDecision
                .builder(AdaptiveAuthenticationDecision.Decision.DENY, "risk-v1")
                .reasonCode("risk_denied").auditReference("audit-1").build());
        assertThrows(IllegalArgumentException.class, () -> denied.confirm(
                operation(), identity(), evidence(), adaptiveRequest()));

        ApolloSensitiveOperationPolicy unavailable = new ApolloSensitiveOperationPolicy(
                new VerificationMethodRegistry(Collections.<VerificationMethodHandler>emptyList()));
        ApolloSensitiveOperationConfirmationAdapter unavailableAdapter = adapter(
                request -> AdaptiveAuthenticationDecision.builder(
                                AdaptiveAuthenticationDecision.Decision.ALLOW, "risk-v1")
                        .finalAcr(AcrLevel.MFA_STRONG).build(), unavailable);
        assertThrows(IllegalArgumentException.class, () -> unavailableAdapter.confirm(
                operation(), identity(), evidence(), adaptiveRequest()));
    }

    @Test
    void redisEvidenceStoreConsumesAtomicallyAndRevalidatesBindings() throws Exception {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        doNothing().when(valueOperations).set(anyString(), anyString(), any(Duration.class));
        RedisOperationConfirmationEvidenceStore store = new RedisOperationConfirmationEvidenceStore(
                redisTemplate, new ObjectMapper(), fixedClock());
        OperationConfirmationEvidence evidence = operationEvidence();
        store.save(evidence);

        ArgumentCaptor<String> json = ArgumentCaptor.forClass(String.class);
        verify(valueOperations).set(anyString(), json.capture(), any(Duration.class));
        when(redisTemplate.execute(any(RedisScript.class), any(java.util.List.class),
                        any(Object.class), any(Object.class), any(Object.class),
                        any(Object.class), any(Object.class), any(Object.class)))
                .thenReturn(json.getValue(), (String) null);

        OperationConfirmationEvidence consumed = store.consume(TenantId.of("tenant-a"), "user-1",
                "SQL_WORK_ORDER_EXECUTE", "operation-1", "hash-1", NOW).orElseThrow(
                () -> new AssertionError("evidence should be consumable"));
        assertEquals(evidence.expiresAt(), consumed.expiresAt());

        assertFalse(store.consume(TenantId.of("tenant-a"), "user-1", "SQL_WORK_ORDER_EXECUTE",
                "operation-1", "hash-1", NOW).isPresent());
        when(redisTemplate.execute(any(RedisScript.class), any(java.util.List.class),
                        any(Object.class), any(Object.class), any(Object.class),
                        any(Object.class), any(Object.class), any(Object.class)))
                .thenReturn(json.getValue());
        assertFalse(store.consume(TenantId.of("tenant-a"), "other-user", "SQL_WORK_ORDER_EXECUTE",
                "operation-1", "hash-1", NOW).isPresent());
        assertFalse(store.consume(TenantId.of("tenant-a"), "user-1", "SQL_WORK_ORDER_EXECUTE",
                "operation-1", "hash-1", evidence.expiresAt()).isPresent());
    }

    private ApolloSensitiveOperationConfirmationAdapter adapter(
            com.github.sparkzxl.iam.server.adaptive.AdaptiveAuthenticationPolicy riskPolicy) {
        VerificationMethodDescriptor descriptor = new VerificationMethodDescriptor(
                VerificationMethod.WEBAUTHN, true, false);
        VerificationMethodHandler handler = mock(VerificationMethodHandler.class);
        when(handler.descriptor()).thenReturn(descriptor);
        ApolloSensitiveOperationPolicy policy = new ApolloSensitiveOperationPolicy(
                new VerificationMethodRegistry(Collections.singleton(handler)));
        return adapter(riskPolicy, policy);
    }

    private ApolloSensitiveOperationConfirmationAdapter adapter(
            com.github.sparkzxl.iam.server.adaptive.AdaptiveAuthenticationPolicy riskPolicy,
            ApolloSensitiveOperationPolicy policy) {
        RecordingStore store = new RecordingStore();
        SensitiveOperationConfirmationService confirmationService = new SensitiveOperationConfirmationService(
                policy, store, new AcrSatisfactionPolicy(), fixedClock());
        return new ApolloSensitiveOperationConfirmationAdapter(
                new FailClosedAdaptiveAuthenticationPolicy(riskPolicy, "risk-v1"),
                confirmationService, store);
    }

    private SensitiveOperation operation() {
        return new SensitiveOperation(TenantId.of("tenant-a"), "user-1", "SQL_WORK_ORDER_EXECUTE",
                "operation-1", "hash-1", NOW.minusSeconds(1), NOW.plusSeconds(300));
    }

    private OperationConfirmationEvidence operationEvidence() {
        return new OperationConfirmationEvidence(TenantId.of("tenant-a"), "user-1",
                "SQL_WORK_ORDER_EXECUTE", "operation-1", "hash-1", AcrLevel.MFA_STRONG.urn(),
                Collections.singleton("WEBAUTHN"), NOW, NOW.plusSeconds(300), "policy-v1");
    }

    private AuthenticatedIdentity identity() {
        return new AuthenticatedIdentity(new IdentityPrincipal("user-1", "user-1", "user-1",
                null, "tenant-a", Collections.emptyMap()), Collections.singleton("read"),
                NOW.minusSeconds(60), Collections.emptyMap());
    }

    private java.util.Collection<FactorEvidence> evidence() {
        return Arrays.asList(
                new FactorEvidence("user-1", "tenant-a", "client-a", "PASSWORD",
                        Collections.singleton(FactorCategory.KNOWLEDGE), false, NOW.minusSeconds(30)),
                new FactorEvidence("user-1", "tenant-a", "client-a", "WEBAUTHN",
                        new LinkedHashSet<>(java.util.Arrays.asList(FactorCategory.POSSESSION,
                                FactorCategory.INHERENCE)), true, NOW.minusSeconds(30)));
    }

    private AdaptiveAuthenticationRequest adaptiveRequest() {
        return new AdaptiveAuthenticationRequest(TenantId.of("tenant-a"), "client-a", "user-1",
                "session-1", AcrLevel.MFA_STRONG, AcrLevel.MFA_STRONG, "risk-1", "signals-hash",
                "risk-v1");
    }

    private Clock fixedClock() {
        return Clock.fixed(NOW, ZoneOffset.UTC);
    }

    /**
     * 录制存储。
     *
     * @author zhouxinlei
     * @since 2026-10-05
     */
    private static final class RecordingStore implements
            com.github.sparkzxl.iam.server.operation.OperationConfirmationEvidenceStore {
        private OperationConfirmationEvidence value;

        /**
         * {@inheritDoc}
         */
        @Override
        public void save(OperationConfirmationEvidence evidence) {
            this.value = evidence;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Optional<OperationConfirmationEvidence> consume(TenantId tenantId, String subject,
                                                               String operationType, String operationReference, String operationHash, Instant now) {
            Optional<OperationConfirmationEvidence> result = value == null ? Optional.empty()
                    : Optional.of(value);
            value = null;
            return result;
        }
    }

    /**
     * SensitiveOperation测试依赖。
     *
     * @author zhouxinlei
     * @since 2026-10-05
     */
    @Configuration
    static class SensitiveOperationTestDependencies {

        @Bean
        VerificationMethodRegistry verificationMethodRegistry() {
            return new VerificationMethodRegistry(Collections.emptyList());
        }

        @Bean
        RedisOps redisOps() {
            RedisOps redisOps = mock(RedisOps.class);
            when(redisOps.getStringRedisTemplate()).thenReturn(mock(StringRedisTemplate.class));
            return redisOps;
        }

        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper();
        }

        @Bean
        com.github.sparkzxl.iam.server.adaptive.AdaptiveAuthenticationPolicy hostAdaptivePolicy() {
            return request -> null;
        }

        @Bean
        com.github.sparkzxl.oauth.iam.authorization.infrastructure.properties.SensitiveOperationProperties
        sensitiveOperationProperties() {
            return new com.github.sparkzxl.oauth.iam.authorization.infrastructure.properties.SensitiveOperationProperties();
        }
    }
}
