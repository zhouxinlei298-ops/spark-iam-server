package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.bucket;

import java.time.Instant;
import java.util.*;
import com.github.sparkzxl.oauth.administration.authentication.application.model.*;
import com.github.sparkzxl.oauth.administration.oauth.application.model.*;
import com.github.sparkzxl.oauth.administration.platform.application.model.*;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssManagementRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssStorageDefinition;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssStorageCheckTask;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssStorageCheckTaskMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 队列防护令牌、配置版本与同目标并发领取回归；不替代真实数据库锁验收。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
class DatabaseOssBucketCheckQueueTest {
    private final Instant now = Instant.parse("2026-10-06T00:00:00Z");
    private final OssManagementRepository configurations = mock(OssManagementRepository.class);

    @Test
    void emptyQueueDoesNotResolveConfiguration() {
        OssStorageCheckTaskMapper mapper = mapper(Collections.emptyList(), 0L, 1);
        assertThat(new DatabaseOssBucketCheckQueue(mapper, configurations).claim("worker", now))
                .isNull();
        verifyNoInteractions(configurations);
    }

    @Test
    void changedRevisionIsRejectedBeforeProviderExecution() {
        OssStorageCheckTaskMapper mapper = mapper(Collections.singletonList(task()), 0L, 1);
        when(configurations.claimVersion(2)).thenReturn(OssStorageDefinition.builder().revision(4).build());
        assertThat(new DatabaseOssBucketCheckQueue(mapper, configurations).claim("worker", now))
                .isNull();
        assertThat(mockingDetails(mapper).getInvocations())
                .anySatisfy(
                        call ->
                                assertThat(call.getMethod().getName())
                                        .isEqualTo("rejectChangedConfiguration"));
    }

    @Test
    void existingValidLeaseForSameConfigPreventsSecondClaim() {
        OssStorageCheckTaskMapper mapper = mapper(Collections.singletonList(task()), 1L, 1);
        when(configurations.claimVersion(2)).thenReturn(OssStorageDefinition.builder().revision(3).build());
        assertThat(new DatabaseOssBucketCheckQueue(mapper, configurations).claim("worker", now))
                .isNull();
        assertThat(mockingDetails(mapper).getInvocations())
                .noneSatisfy(
                        call -> assertThat(call.getMethod().getName()).isEqualTo("startCheck"));
    }

    @Test
    void successfulClaimRetainsExactConfigurationAndIncrementsFence() {
        OssStorageCheckTaskMapper mapper = mapper(Collections.singletonList(task()), 0L, 1);
        OssStorageDefinition definition =
                OssStorageDefinition.builder().revision(3).clientId("fixed").build();
        when(configurations.claimVersion(2)).thenReturn(definition);
        OssBucketCheckAttempt attempt =
                new DatabaseOssBucketCheckQueue(mapper, configurations).claim("worker", now);
        assertThat(attempt.getConfiguration()).isSameAs(definition);
        assertThat(attempt.getFencingToken()).isEqualTo(8);
        assertThat(attempt.getOwner()).isEqualTo("worker");
    }

    @Test
    void lateWorkerCannotConfirmExpiredOrReplacedLease() {
        OssStorageCheckTaskMapper mapper = mapper(Collections.emptyList(), 0L, 0);
        OssBucketCheckAttempt attempt =
                new OssBucketCheckAttempt(
                        1, 8, "worker", "CONNECT", OssStorageDefinition.builder().build());
        OssBucketCheckResult result =
                new OssBucketCheckResult(
                        "SUCCEEDED", "SUPPORTED", true, false, false, "NOT_INTEGRATED", null);
        assertThatThrownBy(
                () ->
                        new DatabaseOssBucketCheckQueue(mapper, configurations)
                                .complete(attempt, result, now))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("桶检查租约已失效");
        verify(mapper)
                .completeCheck(
                        eq(
                                com.github.sparkzxl.oauth.administration.platform.domain.model.oss
                                        .OssStorageCheckStatusEnum.SUCCEEDED),
                        eq(
                                com.github.sparkzxl.oauth.administration.platform.domain.model.oss
                                        .OssStorageCapabilityEnum.SUPPORTED),
                        anyString(),
                        isNull(),
                        eq(java.time.LocalDateTime.ofInstant(now, java.time.ZoneOffset.UTC)),
                        eq(1L),
                        eq(8L),
                        eq("worker"),
                        eq(java.time.LocalDateTime.ofInstant(now, java.time.ZoneOffset.UTC)),
                        eq(
                                com.github.sparkzxl.oauth.administration.platform.infrastructure.oss
                                        .bucket.OssStorageCheckStatementState
                                        .defaults()));
    }

    private static OssStorageCheckTask task() {
        return new OssStorageCheckTask()
                .setId(1L)
                .setConfigId(2L)
                .setConfigRevision(3L)
                .setFencingToken(7L)
                .setOperationType("VERIFY_BUCKET");
    }

    private static OssStorageCheckTaskMapper mapper(
            List<OssStorageCheckTask> tasks, Long running, int updated) {
        return mock(
                OssStorageCheckTaskMapper.class,
                invocation -> {
                    if ("findNextCheck".equals(invocation.getMethod().getName())) return tasks;
                    if ("countOtherRunningChecks".equals(invocation.getMethod().getName()))
                        return running;
                    if (invocation.getMethod().getReturnType() == int.class) return updated;
                    return org.mockito.Answers.RETURNS_DEFAULTS.answer(invocation);
                });
    }
}
