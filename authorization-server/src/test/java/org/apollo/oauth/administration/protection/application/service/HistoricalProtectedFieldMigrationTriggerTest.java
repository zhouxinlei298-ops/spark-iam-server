package org.apollo.oauth.administration.protection.application.service;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.Collections;
import java.util.Optional;
import org.apollo.oauth.administration.protection.application.model.HistoricalProtectedFieldMigrationCycleResult;
import org.apollo.oauth.administration.protection.application.model.HistoricalProtectedFieldMigrationResult;
import org.apollo.oauth.administration.protection.application.service.HistoricalProtectedFieldMigrationTrigger;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 历史保护字段迁移Trigger测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class HistoricalProtectedFieldMigrationTriggerTest {

    @Test
    void mapsManualCycleToSafeAggregatedResult() {
        HistoricalProtectedFieldMigrationCoordinator coordinator =
                mock(HistoricalProtectedFieldMigrationCoordinator.class);
        HistoricalProtectedFieldMigrationCycleResult.FieldResult field =
                new HistoricalProtectedFieldMigrationCycleResult.FieldResult("ORGANIZATION",
                        "ORGANIZATION_CONTACT_PHONE", 1, 6, 2, 1, 3, 1, 1, 1, 0, true, false);
        when(coordinator.executeCycle())
                .thenReturn(new HistoricalProtectedFieldMigrationCycleResult(true, Collections.singletonList(field)));

        HistoricalProtectedFieldMigrationTrigger trigger =
                new HistoricalProtectedFieldMigrationTrigger(coordinator, Optional.of(new SimpleMeterRegistry()));
        HistoricalProtectedFieldMigrationResult result = trigger.executeOnce();

        assertThat(result.getStatus()).isEqualTo("PARTIAL");
        assertThat(result.isLockAcquired()).isTrue();
        assertThat(result.getScanned()).isEqualTo(6);
        assertThat(result.getMigrated()).isEqualTo(2);
        assertThat(result.getSkippedConcurrentChange()).isEqualTo(1);
        assertThat(result.getAlreadyHandled()).isEqualTo(3);
        assertThat(result.getAlreadyProtected()).isEqualTo(1);
        assertThat(result.getBlankNormalized()).isEqualTo(1);
        assertThat(result.getNoMigrationRequired()).isEqualTo(1);
        assertThat(result.getIsolated()).isZero();
        assertThat(result.getFailedFields()).isZero();
        assertThat(result.getFieldResults()).hasSize(1);
        assertThat(result.getFieldResults().get(0).getFieldCode()).isEqualTo("ORGANIZATION_CONTACT_PHONE");
        assertThat(result.getFieldResults().get(0).getAlreadyProtected()).isEqualTo(1);
        assertThat(result.getFieldResults().get(0).getBlankNormalized()).isEqualTo(1);
        assertThat(result.getFieldResults().get(0).getNoMigrationRequired()).isEqualTo(1);
        assertThat(result.getFieldResults().get(0).isExhausted()).isTrue();
    }

    @Test
    void convertsCoordinatorFailureToSafeFailedStatusWithoutExceptionDetails() {
        HistoricalProtectedFieldMigrationCoordinator coordinator =
                mock(HistoricalProtectedFieldMigrationCoordinator.class);
        when(coordinator.executeCycle()).thenThrow(new IllegalStateException("sensitive failure detail"));

        HistoricalProtectedFieldMigrationTrigger trigger =
                new HistoricalProtectedFieldMigrationTrigger(coordinator, Optional.empty());
        HistoricalProtectedFieldMigrationResult result = trigger.executeOnce();

        assertThat(result.getStatus()).isEqualTo("FAILED");
        assertThat(result.isLockAcquired()).isFalse();
        assertThat(result.getScanned()).isZero();
        assertThat(result.getMigrated()).isZero();
        assertThat(result.getIsolated()).isZero();
        assertThat(result.getFailedFields()).isZero();
        assertThat(result.getFieldResults()).isEmpty();
    }
}
