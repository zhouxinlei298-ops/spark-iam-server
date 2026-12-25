package com.github.sparkzxl.oauth.administration.oauth.infrastructure.job;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientSecretRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ClientSecretExpiryNoticeRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.config.ClientSecretExpiryReminderProperties;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.config.ClientSecretLifetimeProperties;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientSecret;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ClientSecretExpiryNotice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 客户端密钥到期提醒任务测试（0014 到期治理）：T-30/T-7/T-1 边界含等号、一次扫描只发最近的
 * 未提醒阈值、重复扫描不重发、已到期行走每日汇总告警、失败重试与上限、lease 多实例互斥、
 * enabled=false 直接返回；expires_at 为 NULL 的存量行按 issued_at + maxLifetime 锚定。
 *
 * @author zhouxinlei
 * @since 2026-12-24
 */
@ExtendWith(MockitoExtension.class)
class ClientSecretExpiryReminderJobTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 24, 9, 0, 0);

    @Mock
    private ApplicationClientSecretRepository clientSecretRepository;
    @Mock
    private ApplicationRepository applicationRepository;
    @Mock
    private ClientSecretExpiryNoticeRepository noticeRepository;
    @Mock
    private ClientSecretJobLease lease;
    @Mock
    private ClientSecretExpiryAlertSender sender;

    private ClientSecretExpiryReminderProperties properties;
    private ClientSecretExpiryReminderJob job;

    @BeforeEach
    void setUp() {
        properties = new ClientSecretExpiryReminderProperties();
        properties.setEnabled(true);
        properties.setInstanceId("test-instance");
        Clock clock = Clock.fixed(Instant.from(NOW.atZone(ZoneId.systemDefault())), ZoneId.systemDefault());
        job = new ClientSecretExpiryReminderJob(properties, new ClientSecretLifetimeProperties(), clock,
                clientSecretRepository, applicationRepository, noticeRepository, lease, sender,
                new SimpleMeterRegistry());
        lenient().when(applicationRepository.getByAppId("app-a")).thenReturn(
                new Application().setAppId("app-a").setAppName("应用A"));
        lenient().when(lease.tryAcquire(any(), any(), any())).thenReturn(true);
        lenient().when(noticeRepository.hasSentNotice(anyLong(), anyInt(), any(LocalDateTime.class)))
                .thenReturn(false);
        lenient().when(noticeRepository.getBySecretAndThreshold(anyLong(), anyInt(), any(LocalDateTime.class)))
                .thenReturn(null);
        // 占位插入成功时由框架回填雪花主键（与 MP ASSIGN_ID 行为一致），收尾更新要用它。
        lenient().when(noticeRepository.tryInsertPending(any(ClientSecretExpiryNotice.class)))
                .thenAnswer(invocation -> {
                    invocation.<ClientSecretExpiryNotice>getArgument(0).setId(5000L);
                    return true;
                });
        lenient().when(sender.sendExpiryReminder(anyString(), anyString(), anyString(), any(LocalDateTime.class),
                any(LocalDateTime.class), anyLong(), anyInt())).thenReturn(true);
    }

    @Test
    void sendsReminderAtExactThresholdBoundaryWithInclusiveComparison() {
        // 阈值含边界：剩余恰好 30 天（到秒）也触发 T-30，正文写实际剩余 30 天。
        LocalDateTime issuedAt = NOW.minusDays(150);
        when(clientSecretRepository.listActiveForExpiryScan(NOW)).thenReturn(Collections.singletonList(
                activeSecret(1L, issuedAt, NOW.plusDays(30))));

        job.scan();

        verify(sender).sendExpiryReminder(eq("app-a"), eq("应用A"), eq("HINT"), eq(issuedAt),
                eq(NOW.plusDays(30)), eq(30L), eq(30));
        verify(noticeRepository).tryInsertPending(any(ClientSecretExpiryNotice.class));
        verify(noticeRepository).markSent(anyLong(), any(LocalDateTime.class), any(LocalDateTime.class));
    }

    @Test
    void onlySendsTheNearestUnsentThresholdWhenTheFirstScanStartsLate() {
        // 首扫已剩 5 天：只发 T-7，不补发 T-30（0014 裁决 Q3）。
        when(clientSecretRepository.listActiveForExpiryScan(NOW)).thenReturn(Collections.singletonList(
                activeSecret(2L, NOW.minusDays(175), NOW.plusDays(5))));

        job.scan();

        ArgumentCaptor<Integer> thresholds = ArgumentCaptor.forClass(Integer.class);
        verify(sender, times(1)).sendExpiryReminder(anyString(), anyString(), anyString(),
                any(LocalDateTime.class), any(LocalDateTime.class), anyLong(), thresholds.capture());
        assertThat(thresholds.getValue()).isEqualTo(7);
    }

    @Test
    void skipsSecretsAlreadyRemindedForTheirNearestThreshold() {
        when(clientSecretRepository.listActiveForExpiryScan(NOW)).thenReturn(Collections.singletonList(
                activeSecret(3L, NOW.minusDays(155), NOW.plusDays(25))));
        when(noticeRepository.hasSentNotice(3L, 30, NOW.plusDays(25))).thenReturn(true);

        job.scan();

        verify(sender, never()).sendExpiryReminder(anyString(), anyString(), anyString(),
                any(LocalDateTime.class), any(LocalDateTime.class), anyLong(), anyInt());
    }

    @Test
    void anchorsNullExpiresAtToIssuedAtPlusMaxLifetime() {
        // expires_at 为 NULL 的存量行：有效到期 = issued_at + 180d，同样参与阈值判定。
        LocalDateTime issuedAt = NOW.minusDays(155);
        when(clientSecretRepository.listActiveForExpiryScan(NOW)).thenReturn(Collections.singletonList(
                activeSecret(4L, issuedAt, null)));

        job.scan();

        verify(sender).sendExpiryReminder(eq("app-a"), eq("应用A"), eq("HINT"), eq(issuedAt),
                eq(NOW.plusDays(25)), eq(25L), eq(30));
    }

    @Test
    void failedSendIsRecordedAndRetriedUntilTheAttemptLimit() {
        when(clientSecretRepository.listActiveForExpiryScan(NOW)).thenReturn(Collections.singletonList(
                activeSecret(5L, NOW.minusDays(160), NOW.plusDays(20))));
        // 已有失败占位（attempt=1，未到上限 3）：本轮继续重试。
        ClientSecretExpiryNotice existing = placeholder(5L, 30, 1, ClientSecretExpiryNotice.STATUS_FAILED);
        when(noticeRepository.getBySecretAndThreshold(5L, 30, NOW.plusDays(20))).thenReturn(existing);
        when(sender.sendExpiryReminder(anyString(), anyString(), anyString(), any(LocalDateTime.class),
                any(LocalDateTime.class), anyLong(), anyInt())).thenReturn(false);

        job.scan();

        verify(noticeRepository).markFailed(existing.getId(), NOW);
        verify(noticeRepository, never()).markSent(anyLong(), any(), any());

        // 到达重试上限：不再发送也不再收尾，留待人工核查。
        when(noticeRepository.getBySecretAndThreshold(5L, 30, NOW.plusDays(20)))
                .thenReturn(placeholder(5L, 30, ClientSecretExpiryReminderProperties.MAX_SEND_ATTEMPTS,
                        ClientSecretExpiryNotice.STATUS_FAILED));
        org.mockito.Mockito.reset(sender);
        lenient().when(sender.sendExpiryReminder(anyString(), anyString(), anyString(), any(LocalDateTime.class),
                any(LocalDateTime.class), anyLong(), anyInt())).thenReturn(true);
        job.scan();
        verify(sender, never()).sendExpiryReminder(anyString(), anyString(), anyString(),
                any(LocalDateTime.class), any(LocalDateTime.class), anyLong(), anyInt());
    }

    @Test
    void expiredActiveSecretsGoToTheDailySummaryInsteadOfReminders() {
        // 已到期（<= now）的 ACTIVE 行不做「即将到期」提醒，进每日汇总告警（0014 裁决 Q4）。
        when(clientSecretRepository.listActiveForExpiryScan(NOW)).thenReturn(Collections.singletonList(
                activeSecret(6L, NOW.minusDays(200), NOW.minusDays(1))));

        job.scan();

        ArgumentCaptor<List<String>> lines = ArgumentCaptor.forClass(List.class);
        verify(sender).sendExpiredSummary(eq(1), lines.capture());
        assertThat(lines.getValue().get(0)).contains("app-a").contains("HINT");
        verify(sender, never()).sendExpiryReminder(anyString(), anyString(), anyString(),
                any(LocalDateTime.class), any(LocalDateTime.class), anyLong(), anyInt());
    }

    @Test
    void scanIsSkippedWhenAnotherInstanceHoldsTheLease() {
        when(lease.tryAcquire(any(), any(), any())).thenReturn(false);

        job.scan();

        verify(clientSecretRepository, never()).listActiveForExpiryScan(any(LocalDateTime.class));
    }

    @Test
    void disabledReminderDoesNothing() {
        properties.setEnabled(false);

        job.scan();

        verify(lease, never()).tryAcquire(anyString(), any(), any());
        verify(clientSecretRepository, never()).listActiveForExpiryScan(any(LocalDateTime.class));
    }

    @Test
    void concurrentPlaceholderFallsBackToTheExistingRecord() {
        when(clientSecretRepository.listActiveForExpiryScan(NOW)).thenReturn(Collections.singletonList(
                activeSecret(7L, NOW.minusDays(160), NOW.plusDays(20))));
        // 第一次读为空、占位冲突、重读发现另一实例已发送：本轮让位不重发。
        when(noticeRepository.getBySecretAndThreshold(7L, 30, NOW.plusDays(20)))
                .thenReturn(null, placeholder(7L, 30, 1, ClientSecretExpiryNotice.STATUS_SENT));
        when(noticeRepository.tryInsertPending(any(ClientSecretExpiryNotice.class))).thenReturn(false);

        job.scan();

        verify(sender, never()).sendExpiryReminder(anyString(), anyString(), anyString(),
                any(LocalDateTime.class), any(LocalDateTime.class), anyLong(), anyInt());
    }

    private ApplicationClientSecret activeSecret(long id, LocalDateTime issuedAt, LocalDateTime expiresAt) {
        return new ApplicationClientSecret()
                .setId(id)
                .setTenantId("tenant-a")
                .setAppId("app-a")
                .setSecretHint("HINT")
                .setStatus("ACTIVE")
                .setIssuedAt(issuedAt)
                .setExpiresAt(expiresAt);
    }

    private ClientSecretExpiryNotice placeholder(long secretId, int thresholdDays, int attemptCount, String status) {
        return new ClientSecretExpiryNotice()
                .setId(9000L + secretId)
                .setSecretId(secretId)
                .setAppId("app-a")
                .setTenantId("tenant-a")
                .setThresholdDays(thresholdDays)
                .setExpirySnapshot(NOW.plusDays(30))
                .setChannel(ClientSecretExpiryNotice.CHANNEL_ALARM)
                .setStatus(status)
                .setAttemptCount(attemptCount);
    }
}
