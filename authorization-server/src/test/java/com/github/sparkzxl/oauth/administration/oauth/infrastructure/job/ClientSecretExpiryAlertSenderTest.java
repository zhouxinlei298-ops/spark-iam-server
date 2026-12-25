package com.github.sparkzxl.oauth.administration.oauth.infrastructure.job;

import com.github.sparkzxl.alarm.entity.AlarmRequest;
import com.github.sparkzxl.alarm.enums.MessageSubType;
import com.github.sparkzxl.alarm.send.AlarmClient;
import java.time.LocalDateTime;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.config.ClientSecretExpiryReminderProperties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 到期提醒通知发送器测试：robot 走配置（默认 error）、消息内容脱敏（只含 appId/名称/
 * 提示尾 4 位/时间/天数/轮换指引，绝无 secret 明文、哈希或路径）、AlarmClient 缺失与
 * 发送异常都降级为 false 不抛出。
 *
 * @author zhouxinlei
 * @since 2026-12-24
 */
@ExtendWith(MockitoExtension.class)
class ClientSecretExpiryAlertSenderTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 24, 9, 0, 0);

    @Mock
    private AlarmClient alarmClient;

    @Test
    void reminderGoesToTheConfiguredRobotAndCarriesNoSecretMaterial() {
        ClientSecretExpiryReminderProperties properties = new ClientSecretExpiryReminderProperties();
        ClientSecretExpiryAlertSender sender = new ClientSecretExpiryAlertSender(alarmClient, properties);

        boolean sent = sender.sendExpiryReminder("app-a", "应用A", "Ab3d",
                NOW.minusDays(173), NOW.plusDays(7), 7L, 7);

        assertThat(sent).isTrue();
        ArgumentCaptor<AlarmRequest> captor = ArgumentCaptor.forClass(AlarmRequest.class);
        verify(alarmClient).designatedRobotSend(eq("error"), eq(MessageSubType.MARKDOWN), captor.capture());
        AlarmRequest request = captor.getValue();
        assertThat(request.getTitle()).contains("T-7");
        // 内容是模板骨架（占位符由 alarm 框架按 variables 渲染），实际值断言在 variables 上。
        assertThat(request.getContent())
                .contains("轮换密钥")
                .contains("****#{[secretHint]}")
                .contains("剩余 #{[remainingDays]} 天");
        assertThat(request.getVariables())
                .containsEntry("appId", "app-a")
                .containsEntry("appName", "应用A")
                .containsEntry("secretHint", "Ab3d")
                .containsEntry("remainingDays", 7L);
        // 脱敏红线：不得出现 secret 明文形态、哈希前缀或任何文件路径。
        assertThat(request.getContent()).doesNotContain("{sha256}", "clientSecret", "secret=");
        assertThat(request.getVariables()).doesNotContainKeys("secret", "secretHash", "path");
    }

    @Test
    void missingAlarmClientDegradesToFalseWithoutThrowing() {
        ClientSecretExpiryAlertSender sender = new ClientSecretExpiryAlertSender(null,
                new ClientSecretExpiryReminderProperties());

        assertThat(sender.sendExpiryReminder("app-a", "应用A", "Ab3d", NOW, NOW.plusDays(7), 7L, 7)).isFalse();
        assertThat(sender.sendExpiredSummary(1, Collections.singletonList("item"))).isFalse();
    }

    @Test
    void sendFailureIsSwallowedAndReportedAsFalse() {
        ClientSecretExpiryAlertSender sender = new ClientSecretExpiryAlertSender(alarmClient,
                new ClientSecretExpiryReminderProperties());
        when(alarmClient.designatedRobotSend(any(), any(), any(AlarmRequest.class)))
                .thenThrow(new IllegalStateException("robot missing"));

        assertThat(sender.sendExpiryReminder("app-a", "应用A", "Ab3d", NOW, NOW.plusDays(7), 7L, 7)).isFalse();
        assertThat(sender.sendExpiredSummary(1, Collections.singletonList("item"))).isFalse();
    }

    @Test
    void expiredSummaryTitlesAndItemsStaySanitized() {
        ClientSecretExpiryAlertSender sender = new ClientSecretExpiryAlertSender(alarmClient,
                new ClientSecretExpiryReminderProperties());

        boolean sent = sender.sendExpiredSummary(2, Collections.singletonList(
                ClientSecretExpiryAlertSender.formatExpiredItem("app-a", "应用A", "Ab3d", NOW.minusDays(1), 1)));

        assertThat(sent).isTrue();
        ArgumentCaptor<AlarmRequest> captor = ArgumentCaptor.forClass(AlarmRequest.class);
        verify(alarmClient).designatedRobotSend(eq("error"), eq(MessageSubType.MARKDOWN), captor.capture());
        assertThat(captor.getValue().getTitle()).contains("已到期仍未轮换");
        assertThat(captor.getValue().getContent()).contains("**2**").contains("****Ab3d").doesNotContain("{sha256}");
    }
}
