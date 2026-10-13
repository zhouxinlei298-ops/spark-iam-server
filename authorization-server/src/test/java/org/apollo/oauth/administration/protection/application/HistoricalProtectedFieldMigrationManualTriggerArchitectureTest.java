package org.apollo.oauth.administration.protection.application;

import org.apollo.oauth.administration.protection.application.service.HistoricalProtectedFieldMigrationTrigger;
import org.apollo.oauth.administration.protection.infrastructure.config.HistoricalProtectedFieldMigrationProperties;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.annotation.Scheduled;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * 历史保护字段迁移人工TriggerArchitecture测试。
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
class HistoricalProtectedFieldMigrationManualTriggerArchitectureTest {

    @Test
    void historicalMigrationHasNoScheduledJobOrSchedulingProperties() throws Exception {
        assertThat(HistoricalProtectedFieldMigrationTrigger.class.getMethod("executeOnce")
                .getAnnotation(Scheduled.class)).isNull();
        assertThatExceptionOfType(NoSuchFieldException.class)
                .isThrownBy(() -> HistoricalProtectedFieldMigrationProperties.class.getDeclaredField("enabled"));
        assertThatExceptionOfType(NoSuchFieldException.class)
                .isThrownBy(() -> HistoricalProtectedFieldMigrationProperties.class.getDeclaredField("fixedDelayMillis"));
    }
}
