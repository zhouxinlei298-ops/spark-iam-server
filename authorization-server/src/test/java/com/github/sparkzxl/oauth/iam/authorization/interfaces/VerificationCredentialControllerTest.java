package com.github.sparkzxl.oauth.iam.authorization.interfaces;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import com.github.sparkzxl.oauth.iam.authorization.application.RecoveryCodeManagementService;
import com.github.sparkzxl.oauth.iam.authorization.application.VerificationCapabilityService;
import com.github.sparkzxl.oauth.iam.authorization.application.VerificationCredentialManagementService;
import com.github.sparkzxl.oauth.iam.authorization.application.model.SmsEnrollmentConfirmDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.SmsEnrollmentStartDTO;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.RequestMapping;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Verification凭证Controller测试。
 *
 * @author zhouxinlei
 * @since 2026-09-12
 */
class VerificationCredentialControllerTest {

    private final VerificationCredentialManagementService service =
            mock(VerificationCredentialManagementService.class);
    private final RecoveryCodeManagementService recoveryCodeService =
            mock(RecoveryCodeManagementService.class);
    private final VerificationCapabilityService capabilityService =
            mock(VerificationCapabilityService.class);
    private final VerificationCredentialController controller =
            new VerificationCredentialController(service, recoveryCodeService, capabilityService);

    @Test
    void controllerStaysInsideTheAdministrationBoundary() {
        RequestMapping mapping = VerificationCredentialController.class.getAnnotation(RequestMapping.class);

        assertThat(mapping).isNotNull();
        assertThat(mapping.value()).containsExactly("/me/verification-credentials");
    }

    @Test
    void listDelegatesToCurrentUserCredentialQuery() {
        when(service.list()).thenReturn(Collections.emptyList());

        assertThat(controller.list()).isEmpty();

        verify(service).list();
    }

    @Test
    void capabilitiesExposeTheServerSideApplicableMethods() {
        when(capabilityService.applicableMethods()).thenReturn(new java.util.LinkedHashSet<>(Arrays.asList(
                com.github.sparkzxl.iam.authentication.VerificationMethod.TOTP,
                com.github.sparkzxl.iam.authentication.VerificationMethod.RECOVERY_CODE)));

        assertThat(controller.capabilities().getMethods()).containsExactly("TOTP", "RECOVERY_CODE");

        verify(capabilityService).applicableMethods();
    }

    @Test
    void disableDelegatesMethodAndInstanceScope() {
        when(service.disable("TOTP", "DEFAULT")).thenReturn(true);

        assertThat(controller.disable("TOTP", "DEFAULT")).isTrue();

        verify(service).disable("TOTP", "DEFAULT");
    }

    @Test
    void smsEnrollmentEndpointsDelegateToTheCredentialService() {
        SmsEnrollmentStartDTO startRequest = new SmsEnrollmentStartDTO();
        startRequest.setPhoneNumber("13800001111");
        when(service.startSmsEnrollment("13800001111")).thenReturn(
                new VerificationCredentialManagementService.SmsEnrollmentView("DEFAULT", "138****1111"));
        when(service.confirmSmsEnrollment("123456")).thenReturn(true);

        org.springframework.http.ResponseEntity<com.github.sparkzxl.oauth.iam.authorization.application.model
                .SmsEnrollmentVO> enrollment = controller.startSmsEnrollment(startRequest);
        assertThat(enrollment.getBody().getTargetMasked()).isEqualTo("138****1111");
        assertThat(enrollment.getHeaders().getCacheControl()).contains("no-store");
        SmsEnrollmentConfirmDTO confirmRequest = new SmsEnrollmentConfirmDTO();
        confirmRequest.setCode("123456");
        assertThat(controller.confirmSmsEnrollment(confirmRequest)).isTrue();

        verify(service).startSmsEnrollment("13800001111");
        verify(service).confirmSmsEnrollment("123456");
    }

    @Test
    void recoveryCodeEndpointsNeverCachePlaintextAndDelegateToTheRecoveryService() {
        when(recoveryCodeService.generate()).thenReturn(new RecoveryCodeManagementService.RecoveryCodeBatchView(
                Arrays.asList("AAAAA-BBBBB-CCCCC"), LocalDateTime.of(2026, 9, 12, 4, 5, 6)));
        when(recoveryCodeService.status()).thenReturn(
                new RecoveryCodeManagementService.RecoveryCodeStatusView(10));
        when(recoveryCodeService.revokeAll()).thenReturn(10);

        org.springframework.http.ResponseEntity<com.github.sparkzxl.oauth.iam.authorization.application.model
                .RecoveryCodeBatchVO> batch = controller.generateRecoveryCodes();
        assertThat(batch.getHeaders().getCacheControl()).contains("no-store");
        assertThat(batch.getBody().getCodes()).containsExactly("AAAAA-BBBBB-CCCCC");
        assertThat(controller.recoveryCodeStatus().getActiveCount()).isEqualTo(10);
        assertThat(controller.revokeRecoveryCodes()).isEqualTo(10);

        verify(recoveryCodeService).generate();
        verify(recoveryCodeService).status();
        verify(recoveryCodeService).revokeAll();
    }
}
