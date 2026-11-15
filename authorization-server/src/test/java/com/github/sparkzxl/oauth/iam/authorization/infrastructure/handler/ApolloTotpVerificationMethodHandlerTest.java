package com.github.sparkzxl.oauth.iam.authorization.infrastructure.handler;

import com.github.sparkzxl.iam.authentication.OtpVerificationProof;
import com.github.sparkzxl.iam.authentication.VerificationCommand;
import com.github.sparkzxl.iam.authentication.VerificationErrorCode;
import com.github.sparkzxl.iam.authentication.VerificationMethod;
import com.github.sparkzxl.iam.authentication.VerificationRequest;
import com.github.sparkzxl.iam.core.exception.IamException;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import com.github.sparkzxl.oauth.iam.authorization.application.model.TotpEnrollmentQrMaterial;
import com.github.sparkzxl.oauth.iam.authorization.application.port.TotpCodeVerifier;
import com.github.sparkzxl.oauth.iam.authorization.application.port.TotpEnrollmentQrGenerator;
import com.github.sparkzxl.oauth.iam.authorization.application.port.VerificationSecretCipher;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.VerificationCredential;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.UserVerificationCredentialRepository;
import com.github.sparkzxl.oauth.iam.authorization.application.service.InteractionTotpEnrollmentStore;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.InteractionTotpEnrollment;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.properties.TotpEnrollmentProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * TOTP 校验错误映射测试。
 *
 * @author zhouxinlei
 * @since 2026-09-15
 */
@ExtendWith(MockitoExtension.class)
class ApolloTotpVerificationMethodHandlerTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2026-09-15T06:00:00Z");

    @Mock
    private TotpCodeVerifier totpCodeVerifier;
    @Mock
    private UserVerificationCredentialRepository credentialRepository;
    @Mock
    private VerificationSecretCipher secretCipher;
    @Mock
    private TotpEnrollmentQrGenerator qrGenerator;
    @Mock
    private InteractionTotpEnrollmentStore enrollmentStore;
    @Mock
    private com.github.sparkzxl.oauth.iam.authorization.application.sensitive.SensitiveOperationChallengeStore challengeStore;

    @Test
    void sameWindowReplayIsRejectedAndDoesNotRecordSuccess() {
        // A-13（2026-11-05）：登录路径消费同窗重放守卫——同 credentialId+code 的 SETNX 已存在即拒绝
        when(credentialRepository.findActive("tenant-a", 42L, VerificationMethod.TOTP.value()))
                .thenReturn(Optional.of(credential()));
        when(secretCipher.decrypt("ciphertext")).thenReturn("secret");
        when(totpCodeVerifier.verify("secret", 123456)).thenReturn(true);
        when(totpCodeVerifier.replayWindowMillis()).thenReturn(210_000L);
        when(challengeStore.tryAcquireTotpReplayGuard("11", "123456", 210_000L)).thenReturn(false);

        assertThatThrownBy(() -> handler().verify(request("123456")))
                .isInstanceOfSatisfying(IamException.class,
                        exception -> assertThat(exception.code())
                                .isEqualTo(VerificationErrorCode.VERIFICATION_CODE_INVALID.code()));

        verify(credentialRepository, org.mockito.Mockito.never()).recordSuccess(any(), anyLong(), any());
    }

    @Test
    void firstUseAcquiresReplayGuardAndRecordsSuccess() {
        when(credentialRepository.findActive("tenant-a", 42L, VerificationMethod.TOTP.value()))
                .thenReturn(Optional.of(credential()));
        when(secretCipher.decrypt("ciphertext")).thenReturn("secret");
        when(totpCodeVerifier.verify("secret", 123456)).thenReturn(true);
        when(totpCodeVerifier.replayWindowMillis()).thenReturn(210_000L);
        when(challengeStore.tryAcquireTotpReplayGuard("11", "123456", 210_000L)).thenReturn(true);

        handler().verify(request("123456"));

        verify(challengeStore).tryAcquireTotpReplayGuard("11", "123456", 210_000L);
        verify(credentialRepository).recordSuccess("tenant-a", 11L, FIXED_INSTANT);
    }

    @Test
    void wrongCodeReturnsStableVerificationCodeInvalid() {
        when(credentialRepository.findActive("tenant-a", 42L, VerificationMethod.TOTP.value()))
                .thenReturn(Optional.of(credential()));
        when(secretCipher.decrypt("ciphertext")).thenReturn("secret");
        when(totpCodeVerifier.verify("secret", 123456)).thenReturn(false);

        assertThatThrownBy(() -> handler().verify(request("123456")))
                .isInstanceOfSatisfying(IamException.class,
                        exception -> assertThat(exception.code())
                                .isEqualTo(VerificationErrorCode.VERIFICATION_CODE_INVALID.code()));

        verify(credentialRepository).recordFailure("tenant-a", 11L, FIXED_INSTANT);
    }

    @Test
    void missingEncryptionKeyRemainsInfrastructureFailure() {
        when(credentialRepository.findActive("tenant-a", 42L, VerificationMethod.TOTP.value()))
                .thenReturn(Optional.of(credential()));
        when(secretCipher.decrypt("ciphertext"))
                .thenThrow(new IllegalStateException("verification secret encryption key is not configured"));

        assertThatThrownBy(() -> handler().verify(request("123456")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("verification secret encryption key is not configured");
    }

    @Test
    void unboundCredentialBeginsInteractionBoundEnrollmentWithoutReplacingIdentity() {
        when(credentialRepository.findActive("tenant-a", 42L, VerificationMethod.TOTP.value()))
                .thenReturn(Optional.empty());
        when(enrollmentStore.find("interaction-1")).thenReturn(Optional.empty());
        when(qrGenerator.generate("alice"))
                .thenReturn(new TotpEnrollmentQrMaterial("JBSWY3DPEHPK3PXP", OTP_AUTH_URI));
        when(secretCipher.encrypt("JBSWY3DPEHPK3PXP")).thenReturn("pending-ciphertext");

        Map<String, Object> publicData = handler().begin(request("123456"));

        // 挑战公开数据只声明"需要先绑定"，一次性 secret 只保留在加密存储里。
        assertThat(publicData).containsEntry("enrollmentRequired", true)
                .doesNotContainKey("otpAuthUri");
        assertThat(String.valueOf(publicData)).doesNotContain("otpauth://")
                .doesNotContain("JBSWY3DPEHPK3PXP");
        verify(credentialRepository).savePendingSecret("tenant-a", 42L, VerificationMethod.TOTP.value(),
                "DEFAULT", "pending-ciphertext", "身份验证器应用", FIXED_INSTANT);
        verify(enrollmentStore).save(any(InteractionTotpEnrollment.class), eq(Duration.ofMinutes(5)));
    }

    @Test
    void pendingEnrollmentIsReusedSoRefreshingThePageKeepsTheSameQr() {
        when(credentialRepository.findActive("tenant-a", 42L, VerificationMethod.TOTP.value()))
                .thenReturn(Optional.empty());
        when(enrollmentStore.find("interaction-1")).thenReturn(Optional.of(enrollment("JBSWY3DPEHPK3PXP")));

        Map<String, Object> publicData = handler().begin(request("123456"));

        assertThat(publicData).containsEntry("enrollmentRequired", true).doesNotContainKey("otpAuthUri");
        verify(qrGenerator, org.mockito.Mockito.never()).generate(any(String.class));
        verify(credentialRepository, org.mockito.Mockito.never())
                .savePendingSecret(any(String.class), anyLong(), any(String.class), any(String.class),
                        any(String.class), any(String.class), any(Instant.class));
    }

    @Test
    void foreignPendingEnrollmentIsRejected() {
        when(credentialRepository.findActive("tenant-a", 42L, VerificationMethod.TOTP.value()))
                .thenReturn(Optional.empty());
        when(enrollmentStore.find("interaction-1")).thenReturn(Optional.of(
                new InteractionTotpEnrollment("interaction-1", "99", "tenant-a", "web-client",
                        "JBSWY3DPEHPK3PXP", OTP_AUTH_URI, FIXED_INSTANT.plusSeconds(300))));

        assertThatThrownBy(() -> handler().begin(request("123456")))
                .isInstanceOfSatisfying(IamException.class,
                        exception -> assertThat(exception.code())
                                .isEqualTo(VerificationErrorCode.VERIFICATION_CODE_INVALID.code()));
    }

    @Test
    void correctCodeActivatesPendingEnrollmentAndConsumesTheChallenge() {
        when(credentialRepository.findActive("tenant-a", 42L, VerificationMethod.TOTP.value()))
                .thenReturn(Optional.empty());
        when(enrollmentStore.find("interaction-1")).thenReturn(Optional.of(enrollment("JBSWY3DPEHPK3PXP")));
        when(credentialRepository.findInstance("tenant-a", 42L, VerificationMethod.TOTP.value(), "DEFAULT"))
                .thenReturn(Optional.of(pendingCredential()));
        when(secretCipher.decrypt("pending-ciphertext")).thenReturn("JBSWY3DPEHPK3PXP");
        when(totpCodeVerifier.verify("JBSWY3DPEHPK3PXP", 123456)).thenReturn(true);
        when(credentialRepository.activatePending(11L, FIXED_INSTANT)).thenReturn(true);

        assertThat(handler().verify(request("123456")).evidence().method())
                .isEqualTo(VerificationMethod.TOTP);

        verify(credentialRepository).activatePending(11L, FIXED_INSTANT);
        verify(enrollmentStore).consume("interaction-1");
    }

    @Test
    void wrongCodeDuringEnrollmentKeepsThePendingBindingAndReportsStableCode() {
        when(credentialRepository.findActive("tenant-a", 42L, VerificationMethod.TOTP.value()))
                .thenReturn(Optional.empty());
        when(enrollmentStore.find("interaction-1")).thenReturn(Optional.of(enrollment("JBSWY3DPEHPK3PXP")));
        when(credentialRepository.findInstance("tenant-a", 42L, VerificationMethod.TOTP.value(), "DEFAULT"))
                .thenReturn(Optional.of(pendingCredential()));
        when(secretCipher.decrypt("pending-ciphertext")).thenReturn("JBSWY3DPEHPK3PXP");
        when(totpCodeVerifier.verify("JBSWY3DPEHPK3PXP", 123456)).thenReturn(false);
        when(enrollmentStore.recordFailedAttempt("interaction-1", Duration.ofMinutes(5))).thenReturn(1);

        assertThatThrownBy(() -> handler().verify(request("123456")))
                .isInstanceOfSatisfying(IamException.class,
                        exception -> assertThat(exception.code())
                                .isEqualTo(VerificationErrorCode.VERIFICATION_CODE_INVALID.code()));

        verify(credentialRepository).recordFailure("tenant-a", 11L, FIXED_INSTANT);
        verify(credentialRepository, org.mockito.Mockito.never()).activatePending(anyLong(), any(Instant.class));
        verify(enrollmentStore, org.mockito.Mockito.never()).consume("interaction-1");
    }

    @Test
    void enrollmentIsUnavailableWithoutAPendingInteractionBinding() {
        when(credentialRepository.findActive("tenant-a", 42L, VerificationMethod.TOTP.value()))
                .thenReturn(Optional.empty());
        when(enrollmentStore.find("interaction-1")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> handler().verify(request("123456")))
                .isInstanceOfSatisfying(IamException.class,
                        exception -> assertThat(exception.code())
                                .isEqualTo(VerificationErrorCode.VERIFICATION_CODE_INVALID.code()));
    }

    private ApolloTotpVerificationMethodHandler handler() {
        ApolloTotpVerificationMethodHandler handler = new ApolloTotpVerificationMethodHandler(totpCodeVerifier,
                credentialRepository, secretCipher, qrGenerator, enrollmentStore, enrollmentProperties());
        handler.setTotpReplayGuard(challengeStore);
        return handler;
    }

    private static TotpEnrollmentProperties enrollmentProperties() {
        TotpEnrollmentProperties properties = new TotpEnrollmentProperties();
        properties.setTtl(Duration.ofMinutes(5));
        return properties;
    }

    private static final String OTP_AUTH_URI =
            "otpauth://totp/AuthCloud:alice?secret=JBSWY3DPEHPK3PXP&issuer=AuthCloud";

    private static InteractionTotpEnrollment enrollment(String secret) {
        return new InteractionTotpEnrollment("interaction-1", "42", "tenant-a", "web-client", secret,
                OTP_AUTH_URI, FIXED_INSTANT.plusSeconds(300));
    }

    private static VerificationCredential pendingCredential() {
        return new VerificationCredential(11L, "tenant-a", 42L, VerificationMethod.TOTP.value(),
                "DEFAULT", VerificationCredential.STATUS_DISABLED, "身份验证器应用", "pending-ciphertext",
                null, null, null, null, 0, null);
    }

    private static VerificationRequest request(String value) {
        return new VerificationRequest("tenant-a", "web-client", "interaction-1", identity(),
                VerificationCommand.complete(VerificationMethod.TOTP, new OtpVerificationProof(value)),
                FIXED_INSTANT);
    }

    private static VerificationCredential credential() {
        return new VerificationCredential(11L, "tenant-a", 42L, VerificationMethod.TOTP.value(),
                "DEFAULT", VerificationCredential.STATUS_ACTIVE, "Authenticator", "ciphertext",
                null, null, null, null, 0, null);
    }

    private static AuthenticatedIdentity identity() {
        return new AuthenticatedIdentity(new IdentityPrincipal("42", "alice", "Alice", null,
                "tenant-a", Collections.emptyMap()), Collections.emptySet(), FIXED_INSTANT,
                Collections.emptyMap());
    }
}
