package org.apollo.oauth.iam.authorization.interfaces;

import java.util.Collections;
import java.util.List;
import org.apollo.oauth.bootstrap.support.advice.GlobalExceptionHandler;
import org.apollo.oauth.iam.authorization.application.PasskeyManagementService;
import org.apollo.oauth.iam.authorization.application.exception.PasskeyConfigurationException;
import org.apollo.oauth.iam.authorization.application.model.PasskeyRenameDTO;
import org.apollo.oauth.iam.authorization.application.model.PasskeyRegistrationOptionsVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.RequestMapping;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * PasskeyManagementController测试。
 *
 * @author zhouxinlei
 * @since 2026-09-12
 */
@ExtendWith(MockitoExtension.class)
class PasskeyManagementControllerTest {

    @Mock
    private PasskeyManagementService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new PasskeyManagementController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void controllerStaysInsideTheAdministrationBoundary() {
        RequestMapping mapping = PasskeyManagementController.class.getAnnotation(RequestMapping.class);

        assertThat(mapping).isNotNull();
        assertThat(mapping.value()).containsExactly("/me/passkeys", "/admin/personal/passkeys");
    }

    @Test
    void registrationOptionsAreNoStore() {
        PasskeyManagementService.PasskeyRegistrationOptions options =
                new PasskeyManagementService.PasskeyRegistrationOptions("challenge-1", Collections.emptyMap(), 123L);
        when(service.startRegistration()).thenReturn(options);

        ResponseEntity<PasskeyRegistrationOptionsVO> response =
                new PasskeyManagementController(service).registrationOptions();

        assertThat(response.getHeaders().getCacheControl()).isEqualTo("no-store");
        assertThat(response.getBody().getChallengeId()).isEqualTo("challenge-1");
        assertThat(response.getBody().getExpiresAt()).isEqualTo(123L);
    }

    @Test
    void passkeyConfigurationFailuresAreClientErrorsWithSafeMessage() throws Exception {
        when(service.startRegistration())
                .thenThrow(new PasskeyConfigurationException("Passkey RP 配置无效，请检查 RP ID 与 origins"));

        mockMvc.perform(post("/admin/personal/passkeys/registration/options"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Passkey RP 配置无效，请检查 RP ID 与 origins"));
    }

    @Test
    void frameworkCredentialLimitIsMappedWithoutRepeatingThePolicy() throws Exception {
        when(service.startRegistration()).thenThrow(new com.github.sparkzxl.iam.webauthn.WebAuthnProtocolException(
                com.github.sparkzxl.iam.webauthn.WebAuthnErrorCodes.CREDENTIAL_LIMIT_REACHED, "credential limit reached"));
        mockMvc.perform(post("/admin/personal/passkeys/registration/options"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Passkey 数量已达上限，请先撤销一条后再添加"));
    }

    @Test
    void unavailableFrameworkPolicyIsNotReportedAsBadUserInput() throws Exception {
        when(service.startRegistration()).thenThrow(new com.github.sparkzxl.iam.webauthn.WebAuthnProtocolException(
                com.github.sparkzxl.iam.webauthn.WebAuthnErrorCodes.POLICY_UNAVAILABLE, "policy unavailable"));
        mockMvc.perform(post("/admin/personal/passkeys/registration/options"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("Passkey 服务暂时不可用，请稍后重试"));
    }

    @Test
    void renameAndRevokeDelegateToCurrentUserService() {
        PasskeyManagementController controller = new PasskeyManagementController(service);
        PasskeyRenameDTO request = new PasskeyRenameDTO();
        request.setDeviceName("Laptop");
        when(service.rename(7L, "Laptop")).thenReturn(true);
        when(service.revoke(7L)).thenReturn(true);

        assertThat(controller.rename(7L, request)).isTrue();
        assertThat(controller.revoke(7L)).isTrue();
        verify(service).rename(7L, "Laptop");
        verify(service).revoke(7L);
    }

    @Test
    void listMapsOnlySafeReadModelFields() {
        PasskeyManagementService.PasskeyCredentialView view =
                new PasskeyManagementService.PasskeyCredentialView(7L, "Laptop", "login.example.com", "ACTIVE",
                        null, null, true, false, false,
                        "00000000-0000-0000-0000-000000000000", "NONE", "none", "internal,hybrid", null);
        when(service.list()).thenReturn(Collections.singletonList(view));

        List<org.apollo.oauth.iam.authorization.application.model.PasskeyCredentialVO> body =
                new PasskeyManagementController(service).list();

        assertThat(body).hasSize(1);
        assertThat(body.get(0).getAaguid()).isEqualTo("00000000-0000-0000-0000-000000000000");
        assertThat(body.get(0).getAttestationType()).isEqualTo("NONE");
        assertThat(body.get(0).getAttestationFormat()).isEqualTo("none");
        assertThat(body.get(0).getTransports()).isEqualTo("internal,hybrid");
    }
}
