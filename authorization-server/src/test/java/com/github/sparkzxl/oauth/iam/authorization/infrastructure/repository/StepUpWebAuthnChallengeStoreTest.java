package com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository;

import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.webauthn.WebAuthnChallengeClaim;
import com.github.sparkzxl.iam.webauthn.WebAuthnChallengePurpose;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.mapper.WebAuthnChallengeMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 步进专用 WebAuthn 挑战存储测试：生命周期必须走 {@code ForStepUp} 方法，不触碰共享方法。
 *
 * @author zhouxinlei
 * @since 2026-11-01
 */
@ExtendWith(MockitoExtension.class)
class StepUpWebAuthnChallengeStoreTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2026-11-01T01:00:00Z");
    /** 与共享实现 now() 同口径：按系统默认时区渲染。 */
    private static final java.time.LocalDateTime EXPECTED_NOW =
            java.time.LocalDateTime.ofInstant(FIXED_INSTANT, java.time.ZoneId.systemDefault());

    @Mock
    private WebAuthnChallengeMapper mapper;

    private StepUpWebAuthnChallengeStore store() {
        return new StepUpWebAuthnChallengeStore(mapper, Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));
    }

    @Test
    void claimUsesTheStepUpMethodsAndReportsUnavailableWithoutReadBack() {
        WebAuthnChallengeClaim claim = new WebAuthnChallengeClaim("challenge-1", TenantId.of("tenant-a"),
                "client-a", "interaction-1", WebAuthnChallengePurpose.VERIFICATION, "42");
        when(mapper.claimForVerificationForStepUp("challenge-1", "tenant-a", "client-a", "interaction-1",
                "VERIFICATION", "42", EXPECTED_NOW)).thenReturn(0);

        assertEquals(Optional.empty(), store().claimForVerification(claim));

        verify(mapper).claimForVerificationForStepUp("challenge-1", "tenant-a", "client-a", "interaction-1",
                "VERIFICATION", "42", EXPECTED_NOW);
        verify(mapper, never()).selectByIdAndTenantForStepUp(anyString(), anyString());
        verify(mapper, never()).selectById(anyString());
        verify(mapper, never()).claimForVerification(anyString(), anyString(), anyString(), anyString(),
                anyString(), anyString(), eq(EXPECTED_NOW));
    }

    @Test
    void claimedChallengeIsReadBackWithTheClaimTenant() {
        WebAuthnChallengeClaim claim = new WebAuthnChallengeClaim("challenge-1", TenantId.of("tenant-a"),
                "client-a", "interaction-1", WebAuthnChallengePurpose.VERIFICATION, "42");
        when(mapper.claimForVerificationForStepUp("challenge-1", "tenant-a", "client-a", "interaction-1",
                "VERIFICATION", "42", EXPECTED_NOW)).thenReturn(1);
        when(mapper.selectByIdAndTenantForStepUp("challenge-1", "tenant-a")).thenReturn(entity());

        assertThat(store().claimForVerification(claim)).isPresent();

        verify(mapper).selectByIdAndTenantForStepUp("challenge-1", "tenant-a");
        verify(mapper, never()).selectById(anyString());
    }

    private static com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.WebAuthnChallengeEntity entity() {
        return new com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.WebAuthnChallengeEntity()
                .setId("challenge-1")
                .setTenantId("tenant-a")
                .setUserId(42L)
                .setInteractionId("interaction-1")
                .setClientId("client-a")
                .setChallengeHash("hash")
                .setRpId("login.example.com")
                .setAllowedOriginsSnapshot("https://login.example.com")
                .setPurpose("VERIFICATION")
                .setStatus("VERIFYING")
                .setAttemptCount(1)
                .setExpiresAt(EXPECTED_NOW.plusMinutes(2))
                .setRequestJson("{}")
                .setPolicyJson("{}");
    }

    @Test
    void pendingLookupUsesTheOpaqueIdQueryAndKeepsExpirySemantics() {
        when(mapper.selectByIdForStepUp("challenge-1")).thenReturn(entity().setStatus("PENDING"));
        when(mapper.selectByIdForStepUp("challenge-expired")).thenReturn(
                entity().setId("challenge-expired").setStatus("PENDING").setExpiresAt(EXPECTED_NOW.minusMinutes(1)));
        when(mapper.selectByIdForStepUp("challenge-failed")).thenReturn(
                entity().setId("challenge-failed").setStatus("FAILED"));

        assertThat(store().findPending("challenge-1")).isPresent();
        assertThat(store().findPending("challenge-expired")).isEmpty();
        assertThat(store().findPending("challenge-failed")).isEmpty();

        verify(mapper, never()).selectById(anyString());
    }

    @Test
    void lifecycleTransitionsUseTheStepUpMethods() {
        store().complete("challenge-1", "completed");
        store().fail("challenge-1", "invalid_proof");
        store().invalidatePending(TenantId.of("tenant-a"), "client-a", "interaction-1",
                WebAuthnChallengePurpose.VERIFICATION, "superseded");

        verify(mapper).completeIfVerifyingForStepUp("challenge-1", EXPECTED_NOW);
        verify(mapper).failActiveChallengeForStepUp("challenge-1", "invalid_proof", EXPECTED_NOW);
        verify(mapper).invalidatePendingForStepUp("tenant-a", "client-a", "interaction-1",
                "VERIFICATION", "superseded", EXPECTED_NOW);
        verify(mapper, never()).completeIfVerifying(anyString(), eq(EXPECTED_NOW));
        verify(mapper, never()).failActiveChallenge(anyString(), anyString(), eq(EXPECTED_NOW));
        verify(mapper, never()).invalidatePending(anyString(), anyString(), anyString(), anyString(),
                anyString(), eq(EXPECTED_NOW));
    }
}
