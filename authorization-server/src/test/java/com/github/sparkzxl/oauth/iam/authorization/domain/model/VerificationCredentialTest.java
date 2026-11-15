package com.github.sparkzxl.oauth.iam.authorization.domain.model;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verification凭证测试。
 *
 * @author zhouxinlei
 * @since 2026-09-12
 */
class VerificationCredentialTest {

    private static final Instant NOW = Instant.parse("2026-09-12T04:05:06Z");

    @Test
    void onlyActiveAndUnlockedCredentialsAreUsable() {
        assertThat(credential("ACTIVE", 0, null).isUsableAt(NOW)).isTrue();
        assertThat(credential("DISABLED", 0, null).isUsableAt(NOW)).isFalse();
        assertThat(credential("RETIRING", 0, null).isUsableAt(NOW)).isFalse();
    }

    @Test
    void fiveConsecutiveFailuresLockTheCredential() {
        assertThat(credential("ACTIVE", 4, null).isLockedAt(NOW)).isFalse();
        assertThat(credential("ACTIVE", VerificationCredential.MAX_CONSECUTIVE_FAILURES, null).isLockedAt(NOW))
                .isTrue();
        assertThat(credential("ACTIVE", VerificationCredential.MAX_CONSECUTIVE_FAILURES, null).isUsableAt(NOW))
                .isFalse();
    }

    @Test
    void futureLockWindowBlocksVerificationUntilItExpires() {
        LocalDateTime futureLock = LocalDateTime.ofInstant(NOW.plusSeconds(60), ZoneId.systemDefault());
        LocalDateTime expiredLock = LocalDateTime.ofInstant(NOW.minusSeconds(60), ZoneId.systemDefault());

        assertThat(credential("ACTIVE", 1, futureLock).isUsableAt(NOW)).isFalse();
        assertThat(credential("ACTIVE", 1, expiredLock).isUsableAt(NOW)).isTrue();
    }

    @Test
    void pendingConfirmationRequiresDisabledStatusWithoutVerification() {
        VerificationCredential pending = new VerificationCredential(7L, "tenant-a", 42L, "TOTP", "DEFAULT",
                VerificationCredential.STATUS_DISABLED, "身份验证器应用", "ciphertext", null, null, null, null, 0, null);
        VerificationCredential activated = new VerificationCredential(7L, "tenant-a", 42L, "TOTP", "DEFAULT",
                VerificationCredential.STATUS_ACTIVE, "身份验证器应用", "ciphertext", null, null,
                LocalDateTime.ofInstant(NOW, ZoneId.systemDefault()), null, 0, null);

        assertThat(pending.isPendingConfirmation()).isTrue();
        assertThat(activated.isPendingConfirmation()).isFalse();
        assertThat(pending.hasBoundTarget()).isFalse();
    }

    private static VerificationCredential credential(String status, int failureCount, LocalDateTime lockedUntil) {
        return new VerificationCredential(7L, "tenant-a", 42L, "TOTP", "DEFAULT", status, "身份验证器应用",
                "ciphertext", null, null, LocalDateTime.ofInstant(NOW, ZoneId.systemDefault()), null,
                failureCount, lockedUntil);
    }
}
