package com.github.sparkzxl.oauth.iam.authorization.application;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Collections;
import com.github.sparkzxl.oauth.iam.authorization.application.port.CurrentSubjectProvider;
import com.github.sparkzxl.oauth.iam.authorization.application.port.RecoveryCodeGenerator;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.AuthenticatedSubject;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.VerificationDigest;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.RecoveryCodeRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Recovery编码Management服务测试。
 *
 * @author zhouxinlei
 * @since 2026-09-12
 */
@ExtendWith(MockitoExtension.class)
class RecoveryCodeManagementServiceTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2026-09-12T04:05:06Z");
    private static final LocalDateTime FIXED_TIMESTAMP =
            LocalDateTime.ofInstant(FIXED_INSTANT, ZoneId.systemDefault());

    @Mock
    private CurrentSubjectProvider subjectProvider;
    @Mock
    private RecoveryCodeGenerator generator;
    @Mock
    private RecoveryCodeRepository recoveryCodeRepository;
    @Mock
    private SecurityActivityAuditPublisher auditPublisher;

    @Test
    void generationReplacesThePreviousBatchWithDigestsOnly() {
        bindSubject();
        when(generator.generate()).thenReturn(Arrays.asList("AAAAA-BBBBB-CCCCC", "DDDDD-EEEEE-FFFFF"));

        RecoveryCodeManagementService.RecoveryCodeBatchView batch = service().generate();

        assertThat(batch.getCodes()).containsExactly("AAAAA-BBBBB-CCCCC", "DDDDD-EEEEE-FFFFF");
        assertThat(batch.getGeneratedAt()).isEqualTo(FIXED_TIMESTAMP);
        verify(recoveryCodeRepository).replaceActiveCodes("tenant-a", 42L,
                Arrays.asList(VerificationDigest.of("AAAAA-BBBBB-CCCCC"),
                        VerificationDigest.of("DDDDD-EEEEE-FFFFF")), FIXED_INSTANT);
        verify(auditPublisher).publishSuccess(
                SecurityActivityAuditPublisher.RECOVERY_CODES_GENERATED,
                new AuthenticatedSubject(42L, "tenant-a", "web-client", "alice", "Alice"));
    }

    @Test
    void generationFailsClosedWithoutAnAuthenticatedSubject() {
        when(subjectProvider.currentSubject())
                .thenThrow(new IllegalStateException("Authenticated request context is required"));

        assertThatIllegalStateException().isThrownBy(() -> service().generate())
                .withMessage("Authenticated request context is required");

        verifyNoInteractions(generator, recoveryCodeRepository);
    }

    @Test
    void generationRejectsAnEmptyBatchWithoutTouchingExistingCodes() {
        bindSubject();
        when(generator.generate()).thenReturn(Collections.emptyList());

        assertThatIllegalStateException().isThrownBy(() -> service().generate())
                .withMessage("No recovery codes were generated");

        verify(recoveryCodeRepository, org.mockito.Mockito.never()).replaceActiveCodes(any(), anyLong(),
                org.mockito.ArgumentMatchers.anyList(), any());
    }

    @Test
    void statusOnlyExposesTheActiveCount() {
        bindSubject();
        when(recoveryCodeRepository.countActive("tenant-a", 42L)).thenReturn(7);

        assertThat(service().status().getActiveCount()).isEqualTo(7);

        assertThat(RecoveryCodeManagementService.RecoveryCodeStatusView.class.getDeclaredFields())
                .extracting(java.lang.reflect.Field::getName)
                .containsExactly("activeCount");
    }

    @Test
    void revokeAllScopesToTheAuthenticatedUser() {
        bindSubject();
        when(recoveryCodeRepository.revokeActive("tenant-a", 42L)).thenReturn(10);

        assertThat(service().revokeAll()).isEqualTo(10);

        verify(recoveryCodeRepository).revokeActive("tenant-a", 42L);
        verify(auditPublisher).publishSuccess(
                SecurityActivityAuditPublisher.RECOVERY_CODES_REVOKED,
                new AuthenticatedSubject(42L, "tenant-a", "web-client", "alice", "Alice"));
    }

    /** 持久化失败时不得发布成功审计。 */
    @Test
    void generationDoesNotPublishSuccessWhenPersistenceFails() {
        bindSubject();
        when(generator.generate()).thenReturn(Collections.singletonList("AAAAA-BBBBB-CCCCC"));
        org.mockito.Mockito.doThrow(new IllegalStateException("database unavailable"))
                .when(recoveryCodeRepository).replaceActiveCodes(any(), anyLong(),
                        org.mockito.ArgumentMatchers.anyList(), any());

        assertThatIllegalStateException().isThrownBy(() -> service().generate());
        verifyNoInteractions(auditPublisher);
    }

    /** 撤销失败时不得发布成功审计。 */
    @Test
    void revokeAllDoesNotPublishSuccessWhenPersistenceFails() {
        bindSubject();
        when(recoveryCodeRepository.revokeActive("tenant-a", 42L))
                .thenThrow(new IllegalStateException("database unavailable"));

        assertThatIllegalStateException().isThrownBy(() -> service().revokeAll());
        verifyNoInteractions(auditPublisher);
    }

    private RecoveryCodeManagementService service() {
        return new RecoveryCodeManagementService(subjectProvider, generator, recoveryCodeRepository,
                Clock.fixed(FIXED_INSTANT, ZoneId.systemDefault()), auditPublisher);
    }

    private void bindSubject() {
        when(subjectProvider.currentSubject())
                .thenReturn(new AuthenticatedSubject(42L, "tenant-a", "web-client", "alice", "Alice"));
    }
}
