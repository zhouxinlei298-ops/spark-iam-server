package com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.VerificationDigest;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.RecoveryCodeEntity;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.mapper.RecoveryCodeMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Recovery编码Repository实现测试。
 *
 * @author zhouxinlei
 * @since 2026-09-12
 */
@ExtendWith(MockitoExtension.class)
class RecoveryCodeRepositoryImplTest {

    private static final Instant NOW = Instant.parse("2026-09-12T04:05:06Z");
    private static final LocalDateTime TIMESTAMP = LocalDateTime.ofInstant(NOW, ZoneId.systemDefault());

    @Mock
    private RecoveryCodeMapper recoveryCodeMapper;

    @Test
    void replacingTheBatchRevokesTheOldCodesAndStoresDigestsOnly() {
        when(recoveryCodeMapper.insert(any(RecoveryCodeEntity.class))).thenReturn(1);
        VerificationDigest first = VerificationDigest.of("AAAAA-BBBBB-CCCCC");
        VerificationDigest second = VerificationDigest.of("DDDDD-EEEEE-FFFFF");

        repository().replaceActiveCodes("tenant-a", 42L, Arrays.asList(first, second), NOW);

        verify(recoveryCodeMapper).disableActive("tenant-a", 42L);
        ArgumentCaptor<RecoveryCodeEntity> entity = ArgumentCaptor.forClass(RecoveryCodeEntity.class);
        verify(recoveryCodeMapper, org.mockito.Mockito.times(2)).insert(entity.capture());
        assertThat(entity.getAllValues().get(0).getCodeHash()).isEqualTo(first.value()).hasSize(64);
        assertThat(entity.getAllValues().get(0).getStatus()).isEqualTo("ACTIVE");
        assertThat(entity.getAllValues().get(0).getCreatedAt()).isEqualTo(TIMESTAMP);
        assertThat(entity.getAllValues().get(0).getCodeHash()).isNotEqualTo("AAAAA-BBBBB-CCCCC");
    }

    @Test
    void replacingWithAnEmptyBatchIsRejectedBeforeTouchingStoredCodes() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> repository().replaceActiveCodes("tenant-a", 42L, null, NOW));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> repository().replaceActiveCodes("tenant-a", 42L,
                        java.util.Collections.emptyList(), NOW));

        verify(recoveryCodeMapper, never()).disableActive(any(), any());
    }

    @Test
    void consumptionUsesTheDigestAndTheApplicationTime() {
        VerificationDigest digest = VerificationDigest.of("AAAAA-BBBBB-CCCCC");
        when(recoveryCodeMapper.consumeActive("tenant-a", 42L, digest.value(), TIMESTAMP)).thenReturn(1);

        assertThat(repository().consumeActive("tenant-a", 42L, digest, NOW)).isTrue();

        verify(recoveryCodeMapper).consumeActive("tenant-a", 42L, digest.value(), TIMESTAMP);
    }

    @Test
    void alreadyConsumedCodesReportFailure() {
        VerificationDigest digest = VerificationDigest.of("AAAAA-BBBBB-CCCCC");
        when(recoveryCodeMapper.consumeActive("tenant-a", 42L, digest.value(), TIMESTAMP)).thenReturn(0);

        assertThat(repository().consumeActive("tenant-a", 42L, digest, NOW)).isFalse();
    }

    private RecoveryCodeRepositoryImpl repository() {
        return new RecoveryCodeRepositoryImpl(recoveryCodeMapper);
    }
}
