package com.github.sparkzxl.oauth.administration.oauth.infrastructure.config;

import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 客户端密钥到期提醒配置默认值、绑定与启动校验测试（0014 到期治理）。
 *
 * @author zhouxinlei
 * @since 2026-12-24
 */
class ClientSecretExpiryReminderPropertiesTest {

    @Test
    void defaultsToDisabledWithDailyCronAnd3071Thresholds() {
        ClientSecretExpiryReminderProperties properties = new ClientSecretExpiryReminderProperties();

        assertThat(properties.isEnabled()).isFalse();
        assertThat(properties.getCron()).isEqualTo("0 0 9 * * ?");
        assertThat(properties.getThresholdDays()).containsExactly(30, 7, 1);
        assertThat(properties.getLeaseSeconds()).isEqualTo(300);
        assertThat(properties.getRobotId()).isEqualTo("error");
        properties.validate();
    }

    @Test
    void bindsFromServerConfiguration() {
        ClientSecretExpiryReminderProperties properties = new Binder(new MapConfigurationPropertySource(
                new java.util.HashMap<String, String>() {{
                    put("spark.iam.client-secret.expiry-reminder.enabled", "true");
                    put("spark.iam.client-secret.expiry-reminder.cron", "0 30 8 * * ?");
                    put("spark.iam.client-secret.expiry-reminder.threshold-days", "60,14");
                    put("spark.iam.client-secret.expiry-reminder.lease-seconds", "120");
                    put("spark.iam.client-secret.expiry-reminder.robot-id", "iam-ops");
                }}))
                .bind("spark.iam.client-secret.expiry-reminder",
                        Bindable.of(ClientSecretExpiryReminderProperties.class)).get();

        assertThat(properties.isEnabled()).isTrue();
        assertThat(properties.getCron()).isEqualTo("0 30 8 * * ?");
        assertThat(properties.getThresholdDays()).containsExactly(60, 14);
        assertThat(properties.getLeaseSeconds()).isEqualTo(120);
        assertThat(properties.getRobotId()).isEqualTo("iam-ops");
        properties.validate();
    }

    @Test
    void sortsAndDeduplicatesThresholdsForScanOrder() {
        ClientSecretExpiryReminderProperties properties = new ClientSecretExpiryReminderProperties();
        properties.setThresholdDays(Arrays.asList(7, 1, 30));

        assertThat(properties.sortedThresholdDays()).containsExactly(1, 7, 30);
    }

    @Test
    void rejectsEmptyThresholds() {
        ClientSecretExpiryReminderProperties properties = new ClientSecretExpiryReminderProperties();
        properties.setThresholdDays(Collections.emptyList());

        assertThatThrownBy(properties::validate).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsNonPositiveThresholds() {
        ClientSecretExpiryReminderProperties properties = new ClientSecretExpiryReminderProperties();
        properties.setThresholdDays(Arrays.asList(30, 0));

        assertThatThrownBy(properties::validate).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsDuplicateThresholds() {
        ClientSecretExpiryReminderProperties properties = new ClientSecretExpiryReminderProperties();
        properties.setThresholdDays(Arrays.asList(7, 7));

        assertThatThrownBy(properties::validate).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsBlankCron() {
        ClientSecretExpiryReminderProperties properties = new ClientSecretExpiryReminderProperties();
        properties.setCron(" ");

        assertThatThrownBy(properties::validate).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsOutOfRangeLeaseSeconds() {
        ClientSecretExpiryReminderProperties properties = new ClientSecretExpiryReminderProperties();
        properties.setLeaseSeconds(0);

        assertThatThrownBy(properties::validate).isInstanceOf(IllegalStateException.class);
        properties.setLeaseSeconds(ClientSecretExpiryReminderProperties.MAX_LEASE_SECONDS + 1);
        assertThatThrownBy(properties::validate).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsBlankRobotId() {
        ClientSecretExpiryReminderProperties properties = new ClientSecretExpiryReminderProperties();
        properties.setRobotId(" ");

        assertThatThrownBy(properties::validate).isInstanceOf(IllegalStateException.class);
    }
}
