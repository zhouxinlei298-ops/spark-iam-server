package com.github.sparkzxl.oauth.iam.authorization.infrastructure.handler;

import com.github.sparkzxl.oauth.administration.platform.domain.model.SmsTemplateEnum;
import com.github.sparkzxl.iam.authentication.OtpVerificationProof;
import com.github.sparkzxl.iam.authentication.VerificationCommand;
import com.github.sparkzxl.iam.authentication.VerificationErrorCode;
import com.github.sparkzxl.iam.authentication.VerificationMethod;
import com.github.sparkzxl.iam.authentication.VerificationRequest;
import com.github.sparkzxl.iam.authentication.VerificationResult;
import com.github.sparkzxl.iam.core.exception.IamException;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.MfaContactFacade;
import com.github.sparkzxl.oauth.iam.authorization.application.port.SmsCodeService;
import com.github.sparkzxl.oauth.iam.authorization.application.port.VerificationSecretCipher;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.VerificationChallengeBinding;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.VerificationCredential;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.UserVerificationCredentialRepository;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository.ApolloVerificationChallengeStore;
import com.github.sparkzxl.oauth.administration.platform.application.port.SmsApiService;
import com.github.sparkzxl.oauth.administration.platform.application.exception.SmsCodeException;
import com.github.sparkzxl.oauth.administration.platform.application.exception.SmsErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Apollo短信OtpVerificationMethod处理器测试。
 *
 * @author zhouxinlei
 * @since 2026-09-12
 */
@ExtendWith(MockitoExtension.class)
class ApolloSmsOtpVerificationMethodHandlerTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2026-09-12T04:05:06Z");
    private static final LocalDateTime FIXED_NOW =
            LocalDateTime.ofInstant(FIXED_INSTANT, ZoneId.systemDefault());
    private static final String PHONE = "+8613800000000";

    @Mock
    private SmsApiService smsApiService;
    @Mock
    private SmsCodeService smsCodeService;
    @Mock
    private MfaContactFacade contactFacade;
    @Mock
    private ApolloVerificationChallengeStore challengeStore;
    @Mock
    private UserVerificationCredentialRepository credentialRepository;
    @Mock
    private VerificationSecretCipher secretCipher;

    @Test
    void beginBindsChallengeBeforeSendingCode() {
        when(contactFacade.revealPhoneNumber(any(), any())).thenReturn(PHONE);
        when(challengeStore.start(any(VerificationChallengeBinding.class), any(Duration.class), eq(FIXED_NOW)))
                .thenReturn("challenge-1");
        when(smsApiService.sendVerificationCode(eq(PHONE), eq(SmsTemplateEnum.LOGIN))).thenReturn(Boolean.TRUE);

        handler().begin(request(VerificationCommand.begin(VerificationMethod.SMS_OTP)));

        ArgumentCaptor<VerificationChallengeBinding> binding =
                ArgumentCaptor.forClass(VerificationChallengeBinding.class);
        verify(challengeStore).invalidate(binding.capture());
        assertThat(binding.getValue().tenantId()).isEqualTo("tenant-a");
        assertThat(binding.getValue().userId()).isEqualTo(42L);
        assertThat(binding.getValue().clientId()).isEqualTo("web-client");
        assertThat(binding.getValue().interactionId()).isEqualTo("interaction-1");
        assertThat(binding.getValue().method()).isEqualTo("SMS_OTP");
        assertThat(binding.getValue().deliveryTarget()).isEqualTo(PHONE);
        verify(challengeStore).start(any(VerificationChallengeBinding.class), eq(Duration.ofMinutes(1)), eq(FIXED_NOW));
        verify(smsApiService).sendVerificationCode(PHONE, SmsTemplateEnum.LOGIN);
    }

    @Test
    void beginExpiresChallengeWhenDeliveryFails() {
        when(contactFacade.revealPhoneNumber(any(), any())).thenReturn(PHONE);
        when(challengeStore.start(any(VerificationChallengeBinding.class), any(Duration.class), any(LocalDateTime.class)))
                .thenReturn("challenge-1");
        when(smsApiService.sendVerificationCode(eq(PHONE), eq(SmsTemplateEnum.LOGIN))).thenReturn(Boolean.FALSE);

        assertThatThrownBy(() -> handler().begin(request(VerificationCommand.begin(VerificationMethod.SMS_OTP))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Unable to send verification code");

        verify(challengeStore, org.mockito.Mockito.times(2)).invalidate(any(VerificationChallengeBinding.class));
    }

    @Test
    void verifyClaimsChallengeBeforeConsumingCode() {
        when(contactFacade.revealPhoneNumber(any(), any())).thenReturn(PHONE);
        when(challengeStore.claim(any(VerificationChallengeBinding.class), eq(FIXED_NOW)))
                .thenReturn(Optional.of("challenge-1"));
        when(smsCodeService.checkVerificationCode(PHONE, "123456", SmsTemplateEnum.LOGIN)).thenReturn(true);
        when(challengeStore.complete("challenge-1", FIXED_NOW)).thenReturn(true);

        VerificationResult result = handler().verify(complete(VerificationMethod.SMS_OTP, "123456"));

        assertThat(result.evidence().method()).isEqualTo(VerificationMethod.SMS_OTP);
        assertThat(result.evidence().subject()).isEqualTo("42");
        assertThat(result.evidence().tenantId()).isEqualTo("tenant-a");
        assertThat(result.evidence().clientId()).isEqualTo("web-client");
        assertThat(result.evidence().verifiedAt()).isEqualTo(FIXED_INSTANT);
        verify(challengeStore).complete("challenge-1", FIXED_NOW);
    }

    @Test
    void verifyFailsClosedWithoutAnActiveChallenge() {
        when(contactFacade.revealPhoneNumber(any(), any())).thenReturn(PHONE);
        when(challengeStore.claim(any(VerificationChallengeBinding.class), eq(FIXED_NOW)))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> handler().verify(complete(VerificationMethod.SMS_OTP, "123456")))
                .isInstanceOfSatisfying(IamException.class,
                        exception -> assertThat(exception.code())
                                .isEqualTo(VerificationErrorCode.VERIFICATION_CODE_INVALID.code()))
                .hasMessage("SMS challenge is not available");

        verifyNoInteractions(smsCodeService);
    }

    @Test
    void verifyRecordsFailureWhenCodeDoesNotMatch() {
        when(contactFacade.revealPhoneNumber(any(), any())).thenReturn(PHONE);
        when(challengeStore.claim(any(VerificationChallengeBinding.class), eq(FIXED_NOW)))
                .thenReturn(Optional.of("challenge-1"));
        when(smsCodeService.checkVerificationCode(PHONE, "123456", SmsTemplateEnum.LOGIN)).thenReturn(false);
        when(challengeStore.fail("challenge-1", 5)).thenReturn(true);

        assertThatThrownBy(() -> handler().verify(complete(VerificationMethod.SMS_OTP, "123456")))
                .isInstanceOfSatisfying(IamException.class,
                        exception -> assertThat(exception.code())
                                .isEqualTo(VerificationErrorCode.VERIFICATION_CODE_INVALID.code()))
                .hasMessage("SMS verification failed");

        verify(challengeStore).fail("challenge-1", 5);
        verify(challengeStore, never()).complete(anyString(), any(LocalDateTime.class));
    }

    @Test
    void verifyRecordsFailureWhenCodeCheckThrows() {
        when(contactFacade.revealPhoneNumber(any(), any())).thenReturn(PHONE);
        when(challengeStore.claim(any(VerificationChallengeBinding.class), eq(FIXED_NOW)))
                .thenReturn(Optional.of("challenge-1"));
        when(smsCodeService.checkVerificationCode(PHONE, "123456", SmsTemplateEnum.LOGIN))
                .thenThrow(new SmsCodeException(SmsErrorCode.SMS_CODE_MATCH_ERROR));
        when(challengeStore.fail("challenge-1", 5)).thenReturn(true);

        assertThatThrownBy(() -> handler().verify(complete(VerificationMethod.SMS_OTP, "123456")))
                .isInstanceOf(SmsCodeException.class);

        verify(challengeStore).fail("challenge-1", 5);
    }

    @Test
    void verifyFailsClosedWhenChallengeWasSupersededDuringVerification() {
        when(contactFacade.revealPhoneNumber(any(), any())).thenReturn(PHONE);
        when(challengeStore.claim(any(VerificationChallengeBinding.class), eq(FIXED_NOW)))
                .thenReturn(Optional.of("challenge-1"));
        when(smsCodeService.checkVerificationCode(PHONE, "123456", SmsTemplateEnum.LOGIN)).thenReturn(true);
        when(challengeStore.complete("challenge-1", FIXED_NOW)).thenReturn(false);

        assertThatThrownBy(() -> handler().verify(complete(VerificationMethod.SMS_OTP, "123456")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("SMS challenge completion failed");
    }

    @Test
    void verifyRejectsProofOfAnotherVerificationMethod() {
        VerificationRequest request = request(VerificationCommand.complete(VerificationMethod.RECOVERY_CODE,
                new com.github.sparkzxl.iam.authentication.RecoveryCodeVerificationProof("recovery-code")));

        assertThatThrownBy(() -> handler().verify(request))
                .isInstanceOfSatisfying(IamException.class,
                        exception -> assertThat(exception.code())
                                .isEqualTo(VerificationErrorCode.VERIFICATION_CODE_INVALID.code()))
                .hasMessage("SMS OTP proof is required");

        verifyNoInteractions(contactFacade, challengeStore, smsCodeService, smsApiService);
    }

    @Test
    void verifyRequiresACompletionCommand() {
        assertThatThrownBy(() -> handler().verify(request(VerificationCommand.begin(VerificationMethod.SMS_OTP))))
                .isInstanceOfSatisfying(IamException.class,
                        exception -> assertThat(exception.code())
                                .isEqualTo(VerificationErrorCode.VERIFICATION_COMMAND_REQUIRED.code()))
                .hasMessage("verification completion command is required");

        verifyNoInteractions(contactFacade, challengeStore, smsCodeService, smsApiService);
    }

    @Test
    void verificationPrefersTheEnrolledPhoneNumberOverTheProfileContact() {
        when(credentialRepository.findActive("tenant-a", 42L, "SMS_OTP"))
                .thenReturn(Optional.of(boundSmsCredential("ciphertext")));
        when(secretCipher.decrypt("ciphertext")).thenReturn("13800001111");
        when(challengeStore.claim(any(VerificationChallengeBinding.class), eq(FIXED_NOW)))
                .thenReturn(Optional.of("challenge-1"));
        when(smsCodeService.checkVerificationCode("13800001111", "123456", SmsTemplateEnum.LOGIN))
                .thenReturn(true);
        when(challengeStore.complete("challenge-1", FIXED_NOW)).thenReturn(true);

        VerificationResult result = handler().verify(complete(VerificationMethod.SMS_OTP, "123456"));

        ArgumentCaptor<VerificationChallengeBinding> binding =
                ArgumentCaptor.forClass(VerificationChallengeBinding.class);
        verify(challengeStore).claim(binding.capture(), eq(FIXED_NOW));
        assertThat(binding.getValue().deliveryTarget()).isEqualTo("13800001111");
        assertThat(result.evidence().method()).isEqualTo(VerificationMethod.SMS_OTP);
        verifyNoInteractions(contactFacade);
    }

    @Test
    void verificationFallsBackToTheProfileContactWithoutAnEnrollment() {
        when(credentialRepository.findActive("tenant-a", 42L, "SMS_OTP")).thenReturn(Optional.empty());
        when(contactFacade.revealPhoneNumber(any(), any())).thenReturn(PHONE);
        when(challengeStore.claim(any(VerificationChallengeBinding.class), eq(FIXED_NOW)))
                .thenReturn(Optional.of("challenge-1"));
        when(smsCodeService.checkVerificationCode(PHONE, "123456", SmsTemplateEnum.LOGIN)).thenReturn(true);
        when(challengeStore.complete("challenge-1", FIXED_NOW)).thenReturn(true);

        handler().verify(complete(VerificationMethod.SMS_OTP, "123456"));

        verify(contactFacade).revealPhoneNumber(any(), any());
        verifyNoInteractions(secretCipher);
    }

    private ApolloSmsOtpVerificationMethodHandler handler() {
        return new ApolloSmsOtpVerificationMethodHandler(smsApiService, smsCodeService, contactFacade, challengeStore,
                credentialRepository, secretCipher);
    }

    private static VerificationCredential boundSmsCredential(String targetCiphertext) {
        return new VerificationCredential(11L, "tenant-a", 42L, "SMS_OTP", "DEFAULT", "ACTIVE", "短信验证",
                null, targetCiphertext, "138****1111", null, null, 0, null);
    }

    private VerificationRequest complete(VerificationMethod method, String value) {
        return request(VerificationCommand.complete(method, new OtpVerificationProof(value)));
    }

    private VerificationRequest request(VerificationCommand command) {
        IdentityPrincipal principal = new IdentityPrincipal("42", "alice", "Alice", null,
                "tenant-a", Collections.emptyMap());
        AuthenticatedIdentity identity = new AuthenticatedIdentity(principal, Collections.emptySet(),
                FIXED_INSTANT, Collections.emptyMap());
        return new VerificationRequest("tenant-a", "web-client", "interaction-1", identity, command, FIXED_INSTANT);
    }
}
