package com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.VerificationChallengeBinding;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.VerificationDigest;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.VerificationChallengeEntity;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.mapper.VerificationChallengeMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * ApolloVerification挑战Store测试。
 *
 * @author zhouxinlei
 * @since 2026-09-12
 */
@ExtendWith(MockitoExtension.class)
class ApolloVerificationChallengeStoreTest {

    private static final LocalDateTime FIXED_NOW =
            LocalDateTime.ofInstant(Instant.parse("2026-09-12T04:05:06Z"), ZoneId.systemDefault());
    private static final Duration TTL = Duration.ofMinutes(1);
    private static final String PHONE = "+8613800000000";

    @Mock
    private VerificationChallengeMapper mapper;

    @Test
    void startPersistsPendingChallengeWithHashedTargetAndExplicitExpiry() {
        when(mapper.insert(any(VerificationChallengeEntity.class))).thenReturn(1);

        String challengeId = store().start(binding(), TTL, FIXED_NOW);

        ArgumentCaptor<VerificationChallengeEntity> entity =
                ArgumentCaptor.forClass(VerificationChallengeEntity.class);
        verify(mapper).insert(entity.capture());
        VerificationChallengeEntity captured = entity.getValue();
        assertThat(challengeId).isNotBlank().isEqualTo(captured.getId());
        assertThat(captured.getTenantId()).isEqualTo("tenant-a");
        assertThat(captured.getUserId()).isEqualTo(42L);
        assertThat(captured.getClientId()).isEqualTo("web-client");
        assertThat(captured.getInteractionId()).isEqualTo("interaction-1");
        assertThat(captured.getFlowSessionReference()).isEqualTo("interaction-1");
        assertThat(captured.getVerificationMethod()).isEqualTo("SMS_OTP");
        assertThat(captured.getProofKind()).isEqualTo("otp");
        assertThat(captured.getStatus()).isEqualTo("PENDING");
        assertThat(captured.getAttempts()).isZero();
        assertThat(captured.getLastSentAt()).isEqualTo(FIXED_NOW);
        assertThat(captured.getCreatedAt()).isEqualTo(FIXED_NOW);
        assertThat(captured.getExpiresAt()).isEqualTo(FIXED_NOW.plus(TTL));
        assertThat(captured.getDeliveryTargetHash()).isEqualTo(VerificationDigest.of(PHONE).value())
                .doesNotContain(PHONE)
                .doesNotContain("13800000000");
        assertThat(captured.getExpectedProofHash()).isNull();
    }

    @Test
    void startFailsClosedWhenPersistenceIsRejected() {
        when(mapper.insert(any(VerificationChallengeEntity.class))).thenReturn(0);

        assertThatThrownBy(() -> store().start(binding(), TTL, FIXED_NOW))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Verification challenge was not persisted");
    }

    @Test
    void claimReturnsEmptyWhenNoChallengeIsActive() {
        when(mapper.findActive("tenant-a", "web-client", "interaction-1", "SMS_OTP", FIXED_NOW)).thenReturn(null);

        assertThat(store().claim(binding(), FIXED_NOW)).isEmpty();

        verify(mapper, never()).claim(any(), any(), any(), any(), any(), any());
    }

    @Test
    void claimReturnsChallengeOnlyWhenAtomicUpdateSucceeds() {
        when(mapper.findActive("tenant-a", "web-client", "interaction-1", "SMS_OTP", FIXED_NOW))
                .thenReturn(new VerificationChallengeEntity().setId("challenge-1"));
        when(mapper.claim("challenge-1", "tenant-a", "web-client", "interaction-1", "SMS_OTP", FIXED_NOW))
                .thenReturn(1);

        assertThat(store().claim(binding(), FIXED_NOW)).contains("challenge-1");
    }

    @Test
    void claimReturnsEmptyWhenAnotherNodeWonTheRace() {
        when(mapper.findActive("tenant-a", "web-client", "interaction-1", "SMS_OTP", FIXED_NOW))
                .thenReturn(new VerificationChallengeEntity().setId("challenge-1"));
        when(mapper.claim("challenge-1", "tenant-a", "web-client", "interaction-1", "SMS_OTP", FIXED_NOW))
                .thenReturn(0);

        assertThat(store().claim(binding(), FIXED_NOW)).isEmpty();
    }

    @Test
    void completesAndFailsWithApplicationSuppliedTime() {
        when(mapper.complete("challenge-1", FIXED_NOW)).thenReturn(1);
        when(mapper.failOrLock("challenge-1", 5)).thenReturn(1);

        assertThat(store().complete("challenge-1", FIXED_NOW)).isTrue();
        assertThat(store().fail("challenge-1", 5)).isTrue();

        verify(mapper).complete("challenge-1", FIXED_NOW);
        verify(mapper).failOrLock("challenge-1", 5);
    }

    @Test
    void invalidateIsScopedToTheChallengeBindingAndMethod() {
        store().invalidate(binding());

        verify(mapper).invalidatePending("tenant-a", "web-client", "interaction-1", "SMS_OTP");
    }

    private ApolloVerificationChallengeStore store() {
        return new ApolloVerificationChallengeStore(mapper);
    }

    private VerificationChallengeBinding binding() {
        return new VerificationChallengeBinding("tenant-a", 42L, "web-client", "interaction-1", "SMS_OTP", PHONE);
    }
}
