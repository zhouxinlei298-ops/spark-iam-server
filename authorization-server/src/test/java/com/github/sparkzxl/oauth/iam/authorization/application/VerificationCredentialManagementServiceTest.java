package com.github.sparkzxl.oauth.iam.authorization.application;

import com.github.sparkzxl.oauth.administration.platform.domain.model.SmsTemplateEnum;
import com.github.sparkzxl.iam.authentication.VerificationMethod;
import com.github.sparkzxl.iam.authentication.VerificationMethodRegistry;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import com.github.sparkzxl.oauth.iam.authorization.application.model.TotpEnrollmentQrMaterial;
import com.github.sparkzxl.oauth.iam.authorization.application.port.CurrentSubjectProvider;
import com.github.sparkzxl.oauth.iam.authorization.application.port.SmsCodeService;
import com.github.sparkzxl.oauth.iam.authorization.application.port.TotpCodeVerifier;
import com.github.sparkzxl.oauth.iam.authorization.application.port.TotpEnrollmentQrGenerator;
import com.github.sparkzxl.oauth.iam.authorization.application.port.VerificationSecretCipher;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.AuthenticatedSubject;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.VerificationCredential;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.UserVerificationCredentialRepository;
import com.github.sparkzxl.oauth.administration.platform.application.port.SmsApiService;
import com.github.sparkzxl.core.support.ArgumentException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Verification凭证Management服务测试。
 *
 * @author zhouxinlei
 * @since 2026-09-12
 */
@ExtendWith(MockitoExtension.class)
class VerificationCredentialManagementServiceTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2026-09-12T04:05:06Z");
    private static final LocalDateTime FIXED_TIMESTAMP =
            LocalDateTime.ofInstant(FIXED_INSTANT, ZoneId.systemDefault());
    private static final String SECRET = "JBSWY3DPEHPK3PXP";
    private static final String CIPHERTEXT = "ciphertext-value";
    private static final String TOTP_DISPLAY_NAME = "身份验证器应用";
    private static final String SMS_DISPLAY_NAME = "短信验证";

    @Mock
    private CurrentSubjectProvider subjectProvider;
    @Mock
    private TotpEnrollmentQrGenerator qrGenerator;
    @Mock
    private VerificationSecretCipher secretCipher;
    @Mock
    private TotpCodeVerifier totpCodeVerifier;
    @Mock
    private UserVerificationCredentialRepository credentialRepository;
    @Mock
    private SmsApiService smsApiService;
    @Mock
    private SmsCodeService smsCodeService;
    @Mock
    private SecurityActivityAuditPublisher auditPublisher;

    @Test
    void managementOperationsFailClosedWithoutAuthenticatedContext() {
        when(subjectProvider.currentSubject())
                .thenThrow(new IllegalStateException("Authenticated request context is required"));

        assertThatIllegalStateException().isThrownBy(() -> service().list())
                .withMessage("Authenticated request context is required");

        verifyNoInteractions(qrGenerator, secretCipher, totpCodeVerifier, credentialRepository);
    }

    @Test
    void startEnrollmentPersistsOnlyCiphertextAndReturnsQrMaterial() {
        bindSubject();
        when(credentialRepository.findInstance("tenant-a", 42L, "TOTP", "DEFAULT")).thenReturn(Optional.empty());
        when(qrGenerator.generate("alice")).thenReturn(new TotpEnrollmentQrMaterial(SECRET,
                "otpauth://totp/AuthCloud:alice?secret=" + SECRET));
        when(secretCipher.encrypt(SECRET)).thenReturn(CIPHERTEXT);

        VerificationCredentialManagementService.TotpEnrollmentView view = service().startTotpEnrollment();

        assertThat(view.getOtpAuthUri()).contains("otpauth://totp/");
        assertThat(view.getInstanceId()).isEqualTo("DEFAULT");
        verify(credentialRepository).savePendingSecret("tenant-a", 42L, "TOTP", "DEFAULT", CIPHERTEXT,
                TOTP_DISPLAY_NAME, FIXED_INSTANT);
    }

    @Test
    void startEnrollmentNeverPersistsThePlaintextSecret() {
        bindSubject();
        when(credentialRepository.findInstance("tenant-a", 42L, "TOTP", "DEFAULT")).thenReturn(Optional.empty());
        when(qrGenerator.generate("alice")).thenReturn(new TotpEnrollmentQrMaterial(SECRET, "otpauth://totp/x"));
        when(secretCipher.encrypt(SECRET)).thenReturn(CIPHERTEXT);

        service().startTotpEnrollment();

        verify(credentialRepository, never()).savePendingSecret(anyString(), anyLong(), anyString(), anyString(),
                eq(SECRET), anyString(), any(Instant.class));
    }

    @Test
    void startEnrollmentRejectsAlreadyActiveTotp() {
        bindSubject();
        when(credentialRepository.findInstance("tenant-a", 42L, "TOTP", "DEFAULT"))
                .thenReturn(Optional.of(credential(7L, "TOTP", "ACTIVE", FIXED_TIMESTAMP, CIPHERTEXT, null)));

        assertThatIllegalStateException().isThrownBy(() -> service().startTotpEnrollment())
                .withMessage("TOTP is already bound");

        verifyNoInteractions(qrGenerator, secretCipher);
    }

    @Test
    void confirmActivatesPendingEnrollmentOnlyAfterCodeIsVerified() {
        bindSubject();
        when(credentialRepository.findInstance("tenant-a", 42L, "TOTP", "DEFAULT"))
                .thenReturn(Optional.of(pendingTotp()));
        when(secretCipher.decrypt(CIPHERTEXT)).thenReturn(SECRET);
        when(totpCodeVerifier.verify(SECRET, 123456)).thenReturn(true);
        when(credentialRepository.activatePending(7L, FIXED_INSTANT)).thenReturn(true);

        assertThat(service().confirmTotpEnrollment("123456")).isTrue();

        verify(credentialRepository).activatePending(7L, FIXED_INSTANT);
        verify(auditPublisher).publishSuccess(
                SecurityActivityAuditPublisher.TOTP_ENROLLMENT_CONFIRMED,
                new AuthenticatedSubject(42L, "tenant-a", "web-client", "alice", "Alice"));
        verify(credentialRepository, never()).recordFailure(anyString(), anyLong(), any(Instant.class));
    }

    @Test
    void confirmRecordsFailureWhenCodeDoesNotMatch() {
        bindSubject();
        when(credentialRepository.findInstance("tenant-a", 42L, "TOTP", "DEFAULT"))
                .thenReturn(Optional.of(pendingTotp()));
        when(secretCipher.decrypt(CIPHERTEXT)).thenReturn(SECRET);
        when(totpCodeVerifier.verify(SECRET, 123456)).thenReturn(false);

        assertThatIllegalArgumentException().isThrownBy(() -> service().confirmTotpEnrollment("123456"))
                .withMessage("TOTP verification failed");

        verify(credentialRepository).recordFailure("tenant-a", 7L, FIXED_INSTANT);
        verify(credentialRepository, never()).activatePending(anyLong(), any(Instant.class));
    }

    @Test
    void confirmFailsClosedWhenActivationLosesTheRace() {
        bindSubject();
        when(credentialRepository.findInstance("tenant-a", 42L, "TOTP", "DEFAULT"))
                .thenReturn(Optional.of(pendingTotp()));
        when(secretCipher.decrypt(CIPHERTEXT)).thenReturn(SECRET);
        when(totpCodeVerifier.verify(SECRET, 123456)).thenReturn(true);

        assertThatIllegalStateException().isThrownBy(() -> service().confirmTotpEnrollment("123456"))
                .withMessage("TOTP enrollment confirmation failed");
    }

    @Test
    void confirmRejectsWhenNoPendingEnrollmentExists() {
        bindSubject();
        when(credentialRepository.findInstance("tenant-a", 42L, "TOTP", "DEFAULT")).thenReturn(Optional.empty());

        assertThatIllegalStateException().isThrownBy(() -> service().confirmTotpEnrollment("123456"))
                .withMessage("No pending TOTP enrollment is available");

        verifyNoInteractions(secretCipher, totpCodeVerifier);
    }

    @Test
    void listNeverExposesSecretMaterial() {
        bindSubject();
        when(credentialRepository.findForManagementByUser("tenant-a", 42L))
                .thenReturn(Collections.singletonList(
                        credential(7L, "TOTP", "ACTIVE", FIXED_TIMESTAMP, CIPHERTEXT, null)));

        List<VerificationCredentialManagementService.VerificationCredentialView> views = service().list();

        assertThat(views).hasSize(1);
        assertThat(views.get(0).getVerificationMethod()).isEqualTo("TOTP");
        assertThat(views.get(0).getStatus()).isEqualTo("ACTIVE");
        assertThat(views.get(0).isPendingConfirmation()).isFalse();
        assertThat(VerificationCredentialManagementService.VerificationCredentialView.class.getDeclaredFields())
                .extracting(java.lang.reflect.Field::getName)
                .noneMatch(name -> name.toLowerCase().contains("secret") || name.toLowerCase().contains("ciphertext"));
    }

    @Test
    void disableScopesToTenantUserMethodAndInstance() {
        bindSubject();
        // D6：被停用的 SMS 之外仍有 ACTIVE TOTP，解绑不触达"最后一个因子"守卫。
        when(credentialRepository.findByUser("tenant-a", 42L))
                .thenReturn(java.util.Arrays.asList(
                        credential(7L, "SMS_OTP", "ACTIVE", FIXED_TIMESTAMP, CIPHERTEXT, null),
                        credential(8L, "TOTP", "ACTIVE", FIXED_TIMESTAMP, CIPHERTEXT, null)));
        when(credentialRepository.disable("tenant-a", 42L, "SMS_OTP", "DEFAULT", FIXED_INSTANT)).thenReturn(true);

        assertThat(service().disable("SMS_OTP", null)).isTrue();

        verify(credentialRepository).disable("tenant-a", 42L, "SMS_OTP", "DEFAULT", FIXED_INSTANT);
        verify(auditPublisher).publishSuccess(
                SecurityActivityAuditPublisher.VERIFICATION_CREDENTIAL_DISABLED,
                new AuthenticatedSubject(42L, "tenant-a", "web-client", "alice", "Alice"));
    }

    @Test
    void disableRejectsWhenItWouldRemoveTheLastStepUpFactor() {
        bindSubject();
        // D6：解绑最后一个步进可达因子直接拒绝（恢复码不计，Passkey 仓储缺省不阻断装配）。
        when(credentialRepository.findByUser("tenant-a", 42L))
                .thenReturn(Collections.singletonList(
                        credential(7L, "SMS_OTP", "ACTIVE", FIXED_TIMESTAMP, CIPHERTEXT, null)));

        assertThatThrownBy(() -> service().disable("SMS_OTP", null))
                .isInstanceOf(ArgumentException.class)
                .hasMessageContaining("不能停用最后一个生效验证因子");
        verify(credentialRepository, never()).disable(anyString(), anyLong(), anyString(), anyString(), any());
    }

    @Test
    void disableAllowsWhenAnActivePasskeyRemains() {
        bindSubject();
        // D6（051 评审修复）：ACTIVE Passkey 计入步进可达因子，最后一个 TOTP 可停用。
        when(credentialRepository.findByUser("tenant-a", 42L))
                .thenReturn(Collections.singletonList(
                        credential(7L, "TOTP", "ACTIVE", FIXED_TIMESTAMP, CIPHERTEXT, null)));
        when(passkeyCredentialRepository.findActiveByUser("tenant-a", 42L))
                .thenReturn(Collections.singletonList(activePasskey()));
        when(credentialRepository.disable("tenant-a", 42L, "TOTP", "DEFAULT", FIXED_INSTANT)).thenReturn(true);

        assertThat(serviceWithPasskeys().disable("TOTP", null)).isTrue();

        // 前置守卫与后置复核各查一次 ACTIVE Passkey。
        verify(passkeyCredentialRepository, times(2)).findActiveByUser("tenant-a", 42L);
        // 051 评审修复回归：守卫必须按 ACTIVE 状态计数，不允许回退到不分状态的 findByUser。
        verify(passkeyCredentialRepository, never()).findByUser(anyString(), anyLong());
        verify(auditPublisher).publishSuccess(
                SecurityActivityAuditPublisher.VERIFICATION_CREDENTIAL_DISABLED,
                new AuthenticatedSubject(42L, "tenant-a", "web-client", "alice", "Alice"));
    }

    @Test
    void disableRejectsWhenOnlyADisabledPasskeyRemains() {
        bindSubject();
        // D6（051 评审修复）：DISABLED Passkey 不再被误计为可达因子——否则
        // "先停 Passkey（无守卫）再停 TOTP"可顺序绕过最后因子守卫。
        when(credentialRepository.findByUser("tenant-a", 42L))
                .thenReturn(Collections.singletonList(
                        credential(7L, "TOTP", "ACTIVE", FIXED_TIMESTAMP, CIPHERTEXT, null)));
        when(passkeyCredentialRepository.findActiveByUser("tenant-a", 42L))
                .thenReturn(Collections.emptyList());

        assertThatThrownBy(() -> serviceWithPasskeys().disable("TOTP", null))
                .isInstanceOf(ArgumentException.class)
                .hasMessageContaining("不能停用最后一个生效验证因子");
        verify(credentialRepository, never()).disable(anyString(), anyLong(), anyString(), anyString(), any());
    }

    @Test
    void disableRollsBackWhenConcurrentDisableLeavesZeroFactors() {
        bindSubject();
        // D6 并发后置复核：前置守卫通过（解绑时另一因子仍 ACTIVE），停用落库后
        // 复核发现归零即抛出（事务回滚），并发双解绑不再能把步进可达因子清零。
        when(credentialRepository.findByUser("tenant-a", 42L))
                .thenReturn(java.util.Arrays.asList(
                        credential(7L, "TOTP", "ACTIVE", FIXED_TIMESTAMP, CIPHERTEXT, null),
                        credential(8L, "SMS_OTP", "ACTIVE", FIXED_TIMESTAMP, CIPHERTEXT, null)))
                .thenReturn(java.util.Arrays.asList(
                        credential(7L, "TOTP", "DISABLED", FIXED_TIMESTAMP, CIPHERTEXT, null),
                        credential(8L, "SMS_OTP", "DISABLED", FIXED_TIMESTAMP, CIPHERTEXT, null)));
        when(credentialRepository.disable("tenant-a", 42L, "SMS_OTP", "DEFAULT", FIXED_INSTANT)).thenReturn(true);

        assertThatThrownBy(() -> service().disable("SMS_OTP", null))
                .isInstanceOf(ArgumentException.class)
                .hasMessageContaining("不能停用最后一个生效验证因子");
        verify(auditPublisher, never()).publishSuccess(
                eq(SecurityActivityAuditPublisher.VERIFICATION_CREDENTIAL_DISABLED), any());
    }

    @Test
    void disableRejectsRecoveryCodesAndUnknownMethods() {
        bindSubject();

        assertThatIllegalArgumentException().isThrownBy(() -> service().disable("RECOVERY_CODE", null))
                .withMessage("recovery codes are managed separately");
        assertThatIllegalArgumentException().isThrownBy(() -> service().disable("PASSWORD", null))
                .withMessage("verification method is invalid");

        verify(credentialRepository, never()).disable(anyString(), anyLong(), anyString(), anyString(),
                any(Instant.class));
    }

    @Test
    void smsEnrollmentStoresEncryptedTargetAndSendsCodeToTheNewNumber() {
        bindSubject();
        when(secretCipher.encrypt("13800001111")).thenReturn(CIPHERTEXT);
        when(smsApiService.sendVerificationCode("13800001111", SmsTemplateEnum.CHANGE_PHONE))
                .thenReturn(Boolean.TRUE);

        VerificationCredentialManagementService.SmsEnrollmentView view =
                service().startSmsEnrollment("13800001111");

        assertThat(view.getTargetMasked()).isEqualTo("138****1111");
        verify(credentialRepository).savePendingTarget("tenant-a", 42L, "SMS_OTP", "DEFAULT", CIPHERTEXT,
                "138****1111", SMS_DISPLAY_NAME, FIXED_INSTANT);
        verify(smsApiService).sendVerificationCode("13800001111", SmsTemplateEnum.CHANGE_PHONE);
        verifyNoInteractions(smsCodeService);
    }

    @Test
    void smsEnrollmentRejectsInvalidPhoneNumberWithoutSendingAnything() {
        bindSubject();

        assertThatIllegalArgumentException().isThrownBy(() -> service().startSmsEnrollment("1380000"))
                .withMessage("phone number is invalid");

        verifyNoInteractions(smsApiService, smsCodeService, secretCipher, credentialRepository);
    }

    @Test
    void smsEnrollmentFailsClosedWhenTheCodeCannotBeDelivered() {
        bindSubject();
        when(secretCipher.encrypt("13800001111")).thenReturn(CIPHERTEXT);
        when(smsApiService.sendVerificationCode("13800001111", SmsTemplateEnum.CHANGE_PHONE))
                .thenReturn(Boolean.FALSE);

        assertThatIllegalStateException().isThrownBy(() -> service().startSmsEnrollment("13800001111"))
                .withMessage("Unable to send verification code");

        verify(credentialRepository).savePendingTarget("tenant-a", 42L, "SMS_OTP", "DEFAULT", CIPHERTEXT,
                "138****1111", SMS_DISPLAY_NAME, FIXED_INSTANT);
    }

    @Test
    void smsEnrollmentConfirmationVerifiesAgainstThePendingTarget() {
        bindSubject();
        when(credentialRepository.findInstance("tenant-a", 42L, "SMS_OTP", "DEFAULT"))
                .thenReturn(Optional.of(pendingSms()));
        when(secretCipher.decrypt(CIPHERTEXT)).thenReturn("13800001111");
        when(smsCodeService.checkVerificationCode("13800001111", "123456", SmsTemplateEnum.CHANGE_PHONE))
                .thenReturn(true);
        when(credentialRepository.activatePending(9L, FIXED_INSTANT)).thenReturn(true);

        assertThat(service().confirmSmsEnrollment("123456")).isTrue();

        verify(credentialRepository).activatePending(9L, FIXED_INSTANT);
        verify(auditPublisher).publishSuccess(
                SecurityActivityAuditPublisher.SMS_ENROLLMENT_CONFIRMED,
                new AuthenticatedSubject(42L, "tenant-a", "web-client", "alice", "Alice"));
    }

    @Test
    void smsEnrollmentConfirmationRejectsMissingPendingBinding() {
        bindSubject();
        when(credentialRepository.findInstance("tenant-a", 42L, "SMS_OTP", "DEFAULT")).thenReturn(Optional.empty());

        assertThatIllegalStateException().isThrownBy(() -> service().confirmSmsEnrollment("123456"))
                .withMessage("No pending SMS enrollment is available");

        verifyNoInteractions(smsCodeService, secretCipher);
    }

    @Test
    void smsEnrollmentConfirmationRecordsFailureWhenCodeDoesNotMatch() {
        bindSubject();
        when(credentialRepository.findInstance("tenant-a", 42L, "SMS_OTP", "DEFAULT"))
                .thenReturn(Optional.of(pendingSms()));
        when(secretCipher.decrypt(CIPHERTEXT)).thenReturn("13800001111");
        when(smsCodeService.checkVerificationCode("13800001111", "123456", SmsTemplateEnum.CHANGE_PHONE))
                .thenReturn(false);

        assertThatIllegalArgumentException().isThrownBy(() -> service().confirmSmsEnrollment("123456"))
                .withMessage("SMS verification failed");

        verify(credentialRepository).recordFailure("tenant-a", 9L, FIXED_INSTANT);
        verify(credentialRepository, never()).activatePending(anyLong(), any(Instant.class));
    }

    @Test
    void smsEnrollmentConfirmationRejectsMalformedCodesBeforeTouchingTheTarget() {
        bindSubject();
        when(credentialRepository.findInstance("tenant-a", 42L, "SMS_OTP", "DEFAULT"))
                .thenReturn(Optional.of(pendingSms()));

        assertThatIllegalArgumentException().isThrownBy(() -> service().confirmSmsEnrollment("12ab"))
                .withMessage("SMS code is invalid");

        verifyNoInteractions(smsCodeService, secretCipher);
    }

    @Mock
    private com.github.sparkzxl.oauth.iam.authorization.domain.repository.PasskeyCredentialRepository passkeyCredentialRepository;

    private VerificationCredentialManagementService service() {
        return new VerificationCredentialManagementService(subjectProvider, qrGenerator, secretCipher,
                totpCodeVerifier, credentialRepository, smsApiService, smsCodeService,
                Clock.fixed(FIXED_INSTANT, ZoneId.systemDefault()),
                new VerificationMethodResolver(new VerificationMethodRegistry(Collections.emptyList())),
                auditPublisher);
    }

    /** 注入 Passkey 仓储（生产经 setter 可选装配）的 D6 分支专用构造。 */
    private VerificationCredentialManagementService serviceWithPasskeys() {
        VerificationCredentialManagementService instance = service();
        instance.setPasskeyCredentialRepository(passkeyCredentialRepository);
        return instance;
    }

    private void bindSubject() {
        when(subjectProvider.currentSubject())
                .thenReturn(new AuthenticatedSubject(42L, "tenant-a", "web-client", "alice", "Alice"));
    }

    private static VerificationCredential pendingTotp() {
        return credential(7L, "TOTP", "DISABLED", null, CIPHERTEXT, null);
    }

    private static VerificationCredential pendingSms() {
        return credential(9L, "SMS_OTP", "DISABLED", null, null, CIPHERTEXT);
    }

    private static com.github.sparkzxl.oauth.iam.authorization.domain.model.PasskeyCredential activePasskey() {
        return new com.github.sparkzxl.oauth.iam.authorization.domain.model.PasskeyCredential(21L, "tenant-a", 42L,
                "Y3JlZGVudGlhbC1h", "Laptop", "login.example.com",
                com.github.sparkzxl.oauth.iam.authorization.domain.model.PasskeyCredential.STATUS_ACTIVE,
                FIXED_TIMESTAMP, FIXED_TIMESTAMP, true, true, false, null, null, null, null, null);
    }

    private static VerificationCredential credential(long id, String method, String status,
                                                     LocalDateTime verifiedAt, String secretCiphertext,
                                                     String targetCiphertext) {
        return new VerificationCredential(id, "tenant-a", 42L, method, "DEFAULT", status,
                VerificationMethod.SMS_OTP.value().equals(method) ? SMS_DISPLAY_NAME : TOTP_DISPLAY_NAME,
                secretCiphertext, targetCiphertext, targetCiphertext == null ? null : "138****1111",
                verifiedAt, null, 0, null);
    }
}
