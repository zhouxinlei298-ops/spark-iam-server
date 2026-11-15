package com.github.sparkzxl.oauth.administration.oauth.interfaces;

import java.util.Arrays;
import java.util.Collections;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ApplicationVerificationPolicyAdministrationService;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationVerificationPolicyDefinition;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationVerificationPolicyUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationVerificationPolicyVO;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 应用Verification策略Controller测试。
 *
 * @author zhouxinlei
 * @since 2026-09-16
 */
class ApplicationVerificationPolicyControllerTest {

    private final ApplicationVerificationPolicyAdministrationService service =
            mock(ApplicationVerificationPolicyAdministrationService.class);

    @Test
    void controllerUsesTheMigratedVerificationPolicyRoute() {
        RequestMapping mapping = ApplicationVerificationPolicyController.class.getAnnotation(RequestMapping.class);

        assertThat(mapping).isNotNull();
        assertThat(mapping.value()).containsExactly("/admin/application/verification-policy");
    }

    @Test
    void getByAppIdIsNoStoreAndReturnsThePolicyView() {
        when(service.find("master")).thenReturn(definition());

        ResponseEntity<ApplicationVerificationPolicyVO> response =
                new ApplicationVerificationPolicyController(service).getByAppId("master");

        assertThat(response.getHeaders().getCacheControl()).contains("no-store");
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getAppId()).isEqualTo("master");
        assertThat(response.getBody().getAllowedVerificationMethods()).containsExactly("TOTP", "SMS_OTP");
    }

    @Test
    void updateDelegatesTheNewPolicyModel() {
        when(service.update(org.mockito.ArgumentMatchers.any())).thenReturn(definition());
        ApplicationVerificationPolicyUpdateDTO request = new ApplicationVerificationPolicyUpdateDTO();
        request.setAppId("master");
        request.setEnabled(true);
        request.setTriggerMode("ALWAYS");
        request.setAllowedVerificationMethods(Arrays.asList("TOTP", "SMS_OTP"));
        request.setDefaultVerificationMethod("TOTP");
        request.setUserChoiceAllowed(true);

        ApplicationVerificationPolicyVO response =
                new ApplicationVerificationPolicyController(service).update(request);

        assertThat(response.getDefaultVerificationMethod()).isEqualTo("TOTP");
        verify(service).update(org.mockito.ArgumentMatchers.any());
    }

    private static ApplicationVerificationPolicyDefinition definition() {
        return new ApplicationVerificationPolicyDefinition(1L, "master", "master", true, "ALWAYS",
                Collections.emptySet(), Arrays.asList("TOTP", "SMS_OTP"), "TOTP", true,
                null, null, null);
    }
}
