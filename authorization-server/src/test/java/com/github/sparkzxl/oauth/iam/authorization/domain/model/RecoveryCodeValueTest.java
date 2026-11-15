package com.github.sparkzxl.oauth.iam.authorization.domain.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * Recovery编码值测试。
 *
 * @author zhouxinlei
 * @since 2026-09-12
 */
class RecoveryCodeValueTest {

    @Test
    void normalisesCaseAndWhitespaceBeforeHashing() {
        RecoveryCodeValue value = RecoveryCodeValue.of(" aaaaa-bbbbb-ccccc ");

        assertThat(value.normalized()).isEqualTo("AAAAA-BBBBB-CCCCC");
        assertThat(value.digest()).isEqualTo(VerificationDigest.of("AAAAA-BBBBB-CCCCC"));
        assertThat(value.digest().value()).hasSize(64).doesNotContain("AAAAA-BBBBB-CCCCC");
    }

    @Test
    void rejectsMalformedOrAmbiguousCodes() {
        assertThatIllegalArgumentException().isThrownBy(() -> RecoveryCodeValue.of(null));
        assertThatIllegalArgumentException().isThrownBy(() -> RecoveryCodeValue.of("AAAAA-BBBBB"));
        assertThatIllegalArgumentException().isThrownBy(() -> RecoveryCodeValue.of("AAAAA-BBBBB-CCCC0"));
        assertThatIllegalArgumentException().isThrownBy(() -> RecoveryCodeValue.of("AAAAA-BBBBB-CCCCO"));
        assertThatIllegalArgumentException().isThrownBy(() -> RecoveryCodeValue.of("AAAAA-BBBBB-CCCCI"));
    }

    @Test
    void recoveryCodesAreSingleUseDomainObjects() {
        VerificationDigest digest = VerificationDigest.of("AAAAA-BBBBB-CCCCC");

        assertThat(RecoveryCode.active(digest).isUsable()).isTrue();
        assertThat(RecoveryCode.active(digest).isUsed()).isFalse();
        assertThat(new RecoveryCode(digest, RecoveryCode.STATUS_USED).isUsable()).isFalse();
        assertThat(new RecoveryCode(digest, RecoveryCode.STATUS_USED).isUsed()).isTrue();
        assertThat(new RecoveryCode(digest, RecoveryCode.STATUS_DISABLED).isUsable()).isFalse();
    }

    @Test
    void digestsAreStableAndRejectBlankMaterial() {
        assertThat(VerificationDigest.of("13800000000").value())
                .isEqualTo(VerificationDigest.of("13800000000").value())
                .hasSize(64)
                .matches("[0-9a-f]{64}");
        assertThatIllegalArgumentException().isThrownBy(() -> VerificationDigest.of("  "));
        assertThatIllegalArgumentException().isThrownBy(() -> VerificationDigest.ofHex("NOT-A-DIGEST"));
    }
}
