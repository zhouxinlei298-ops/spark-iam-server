package com.github.sparkzxl.oauth.administration.principal.infrastructure.job;

import com.github.sparkzxl.oauth.administration.principal.infrastructure.cache.PublicPasswordResetExecutionRegistry;
import java.util.LinkedHashMap;
import java.util.Map;
import com.github.sparkzxl.oauth.administration.principal.application.port.PublicPasswordResetCredentialRevoker;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter.UnavailablePublicPasswordResetCredentialRevoker;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.config.PublicPasswordResetRevocationProperties;
import org.junit.jupiter.api.Test;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.repository.PublicPasswordResetRevocationTransactions;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

/** 生产默认关闭与配置绑定检查，不启动真实撤销服务。 */
class PublicPasswordResetRevocationDispatcherTest {
    private final PublicPasswordResetRevocationTransactions transactions = mock(PublicPasswordResetRevocationTransactions.class);
    private final PublicPasswordResetExecutionRegistry registry = mock(PublicPasswordResetExecutionRegistry.class);
    private static final String FLOW = "00000000-0000-0000-0000-000000000001";

    @Test
    void defaultAndUnavailableAdapterDoNotClaimEvenWhenSwitchIsEnabled() {
        PublicPasswordResetRevocationProperties policy = new PublicPasswordResetRevocationProperties();
        PublicPasswordResetCredentialRevoker unavailable = new UnavailablePublicPasswordResetCredentialRevoker();
        assertThat(new PublicPasswordResetRevocationDispatcher(transactions, unavailable, policy, registry)
                .dispatch("tenant-a", FLOW)).isEqualTo(PublicPasswordResetRevocationDispatcher.Outcome.DISABLED);
        policy.setEnabled(true);
        assertThat(new PublicPasswordResetRevocationDispatcher(transactions, unavailable, policy, registry)
                .dispatch("tenant-a", FLOW)).isEqualTo(PublicPasswordResetRevocationDispatcher.Outcome.DISABLED);
        assertThat(unavailable.available()).isFalse();
        assertThatThrownBy(() -> unavailable.revoke("tenant-a", FLOW, 7L, 4, 1L)).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(transactions, registry);
    }

    @Test
    void configurationBindsAndInvalidLimitsCannotConstructDispatcher() {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("spark.iam.public-account.revocation.enabled", true);
        values.put("spark.iam.public-account.revocation.batch-size", 7);
        values.put("spark.iam.public-account.revocation.poll-delay-millis", 2000);
        values.put("spark.iam.public-account.revocation.max-attempts", 3);
        values.put("spark.iam.public-account.revocation.lease-seconds", 30);
        values.put("spark.iam.public-account.revocation.retry-delay-seconds", 10);
        values.put("spark.iam.public-account.revocation.transaction-timeout-seconds", 5);
        PublicPasswordResetRevocationProperties policy = new Binder(new MapConfigurationPropertySource(values))
                .bind("spark.iam.public-account.revocation", Bindable.of(PublicPasswordResetRevocationProperties.class)).get();
        assertThat(policy.isEnabled()).isTrue();
        assertThat(policy.getBatchSize()).isEqualTo(7);
        assertThat(policy.getPollDelayMillis()).isEqualTo(2000);
        assertThat(policy.getMaxAttempts()).isEqualTo(3);
        assertThat(policy.getLeaseSeconds()).isEqualTo(30);
        assertThat(policy.getRetryDelaySeconds()).isEqualTo(10);
        assertThat(policy.getTransactionTimeoutSeconds()).isEqualTo(5);
        policy.setBatchSize(101);
        assertThatThrownBy(policy::validate).isInstanceOf(IllegalArgumentException.class);
        policy.setBatchSize(7);
        policy.setPollDelayMillis(999);
        assertThatThrownBy(policy::validate).isInstanceOf(IllegalArgumentException.class);
        policy.setPollDelayMillis(2000);
        policy.setMaxAttempts(0);
        assertThatThrownBy(() -> new PublicPasswordResetRevocationDispatcher(transactions,
                new UnavailablePublicPasswordResetCredentialRevoker(), policy, registry))
                .isInstanceOf(IllegalArgumentException.class);
        policy.setMaxAttempts(3);
        policy.setTransactionTimeoutSeconds(30);
        assertThatThrownBy(() -> new PublicPasswordResetRevocationDispatcher(transactions,
                new UnavailablePublicPasswordResetCredentialRevoker(), policy, registry))
                .isInstanceOf(IllegalArgumentException.class);
    }
    @Test
    void existingRegistrationSkipsDatabaseAndAdapter() {
        PublicPasswordResetRevocationProperties policy = new PublicPasswordResetRevocationProperties();
        policy.setEnabled(true);
        PublicPasswordResetCredentialRevoker revoker = mock(PublicPasswordResetCredentialRevoker.class);
        when(revoker.available()).thenReturn(true);
        when(registry.register("tenant-a", FLOW, 60000L)).thenReturn(java.util.Optional.empty());
        PublicPasswordResetRevocationDispatcher dispatcher = new PublicPasswordResetRevocationDispatcher(
                transactions, revoker, policy, registry);
        assertThat(dispatcher.dispatch("tenant-a", FLOW)).isEqualTo(PublicPasswordResetRevocationDispatcher.Outcome.NOT_CLAIMED);
        verifyNoInteractions(transactions);
        verify(revoker, never()).revoke(anyString(), anyString(), anyLong(), anyLong(), anyLong());
    }

    @Test
    void redisFailureCannotFallBackToDatabaseClaim() {
        PublicPasswordResetRevocationProperties policy = new PublicPasswordResetRevocationProperties();
        policy.setEnabled(true);
        PublicPasswordResetCredentialRevoker revoker = mock(PublicPasswordResetCredentialRevoker.class);
        when(revoker.available()).thenReturn(true);
        when(registry.register("tenant-a", FLOW, 60000L)).thenThrow(new IllegalStateException("test Redis unavailable"));
        PublicPasswordResetRevocationDispatcher dispatcher = new PublicPasswordResetRevocationDispatcher(
                transactions, revoker, policy, registry);
        assertThatThrownBy(() -> dispatcher.dispatch("tenant-a", FLOW)).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(transactions);
        verify(revoker, never()).revoke(anyString(), anyString(), anyLong(), anyLong(), anyLong());
    }

    /** 历史用户行版本不能替代世代；有效认领必须终止且不得触发外部撤销。 */
    @Test
    void legacyClaimCannotInvokeRevokerOrBePromotedToCurrentGeneration() {
        PublicPasswordResetRevocationProperties policy = new PublicPasswordResetRevocationProperties();
        policy.setEnabled(true);
        PublicPasswordResetCredentialRevoker revoker = mock(PublicPasswordResetCredentialRevoker.class);
        when(revoker.available()).thenReturn(true);
        when(registry.register("tenant-a", FLOW, 60000L)).thenReturn(java.util.Optional.of("owner"));
        com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.PublicPasswordResetRevocation legacy =
                new com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.PublicPasswordResetRevocation();
        legacy.setSubjectId(7L);
        legacy.setCredentialVersion(99);
        legacy.setClaimVersion(1L);
        when(transactions.claim("tenant-a", FLOW)).thenReturn(legacy);
        when(transactions.rejectUnboundGeneration("tenant-a", FLOW, 1L)).thenReturn(true);
        PublicPasswordResetRevocationDispatcher dispatcher = new PublicPasswordResetRevocationDispatcher(
                transactions, revoker, policy, registry);
        assertThat(dispatcher.dispatch("tenant-a", FLOW)).isEqualTo(PublicPasswordResetRevocationDispatcher.Outcome.FAILED);
        verify(transactions).rejectUnboundGeneration("tenant-a", FLOW, 1L);
        verify(revoker, never()).revoke(anyString(), anyString(), anyLong(), anyLong(), anyLong());
    }

}
