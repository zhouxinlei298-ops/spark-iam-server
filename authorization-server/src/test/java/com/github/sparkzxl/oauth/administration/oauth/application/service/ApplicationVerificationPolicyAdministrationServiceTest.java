package com.github.sparkzxl.oauth.administration.oauth.application.service;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationVerificationPolicyCommand;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationVerificationPolicyDefinition;
import com.github.sparkzxl.oauth.administration.oauth.application.port.ApplicationVerificationPolicyAdministrationStore;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 应用附加验证策略管理服务回归测试。
 *
 * @author zhouxinlei
 * @since 2026-09-16
 */
class ApplicationVerificationPolicyAdministrationServiceTest {

    private final CurrentTenantProvider tenantProvider = mock(CurrentTenantProvider.class);
    private final ApplicationVerificationPolicyAdministrationStore store =
            mock(ApplicationVerificationPolicyAdministrationStore.class);

    @Test
    void findReadsTheCurrentTenantsPolicy() {
        when(tenantProvider.currentTenantId()).thenReturn("master");
        ApplicationVerificationPolicyDefinition definition = definition();
        when(store.find("master", "master")).thenReturn(Optional.of(definition));

        assertThat(service().find(" master ")).isSameAs(definition);
    }

    @Test
    void protocolRelativeGuidanceUrlIsRejected() {
        // A-22（2026-11-05）：`//evil.com` / `\\evil.com` 是协议相对地址，不得按站内路径放行
        when(tenantProvider.currentTenantId()).thenReturn("master");
        ApplicationVerificationPolicyCommand command = new ApplicationVerificationPolicyCommand();
        command.setAppId("master");
        command.setEnabled(true);
        command.setTriggerMode("on_high_acr");
        command.setAllowedVerificationMethods(Arrays.asList("totp"));
        command.setDefaultVerificationMethod("totp");
        command.setTargetAcr("urn:spark-iam:acr:mfa-strong");
        command.setEnrollmentGuidanceUrl("//evil.com");

        assertThatThrownBy(() -> service().update(command))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("协议相对地址");

        command.setEnrollmentGuidanceUrl("\\evil.com");
        assertThatThrownBy(() -> service().update(command))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("协议相对地址");

        // 站内路径与显式 HTTP(S) 仍放行
        command.setEnrollmentGuidanceUrl("/personal/setting");
        assertThatCode(() -> service().update(command)).doesNotThrowAnyException();
        command.setEnrollmentGuidanceUrl("https://docs.example.test/mfa");
        assertThatCode(() -> service().update(command)).doesNotThrowAnyException();
    }

    @Test
    void updateNormalizesAndPersistsTheMigratedPolicyModel() {
        when(tenantProvider.currentTenantId()).thenReturn("master");
        when(store.save(eq("master"), any(ApplicationVerificationPolicyCommand.class)))
                .thenAnswer(invocation -> definition());
        ApplicationVerificationPolicyCommand command = new ApplicationVerificationPolicyCommand();
        command.setAppId(" master ");
        command.setEnabled(true);
        command.setTriggerMode("on_high_acr");
        command.setAllowedVerificationMethods(Arrays.asList("totp", "sms_otp"));
        command.setDefaultVerificationMethod("sms_otp");
        command.setUserChoiceAllowed(true);
        command.setTargetAcr("urn:spark-iam:acr:mfa-strong");
        command.setTriggerScopes(Arrays.asList(" openid ", " "));
        command.setEnrollmentGuidanceMessage(" 请先绑定验证方式 ");
        command.setEnrollmentGuidanceUrl(" /user/setting ");

        assertThat(service().update(command).getAppId()).isEqualTo("master");

        ArgumentCaptor<ApplicationVerificationPolicyCommand> captor =
                ArgumentCaptor.forClass(ApplicationVerificationPolicyCommand.class);
        verify(store).save(eq("master"), captor.capture());
        ApplicationVerificationPolicyCommand saved = captor.getValue();
        assertThat(saved.getAppId()).isEqualTo("master");
        assertThat(saved.getTriggerMode()).isEqualTo("ON_HIGH_ACR");
        assertThat(saved.getAllowedVerificationMethods()).containsExactly("TOTP", "SMS_OTP");
        assertThat(saved.getDefaultVerificationMethod()).isEqualTo("SMS_OTP");
        assertThat(saved.isUserChoiceAllowed()).isTrue();
        assertThat(saved.getTriggerScopes()).containsExactly("openid");
        assertThat(saved.getTargetAcr()).isEqualTo("urn:spark-iam:acr:mfa-strong");
        assertThat(saved.getEnrollmentGuidanceMessage()).isEqualTo("请先绑定验证方式");
        assertThat(saved.getEnrollmentGuidanceUrl()).isEqualTo("/user/setting");
    }

    @Test
    void updateFailsClosedForUnsupportedMethodAndMissingSensitiveScopes() {
        when(tenantProvider.currentTenantId()).thenReturn("master");
        ApplicationVerificationPolicyCommand command = new ApplicationVerificationPolicyCommand();
        command.setAppId("master");
        command.setEnabled(true);
        command.setTriggerMode("ALWAYS");
        command.setAllowedVerificationMethods(Arrays.asList("RECOVERY_CODE"));
        command.setDefaultVerificationMethod("RECOVERY_CODE");

        assertThatThrownBy(() -> service().update(command))
                .hasMessageContaining("不支持的附加验证方式");

        command.setAllowedVerificationMethods(Arrays.asList("TOTP"));
        command.setDefaultVerificationMethod("TOTP");
        command.setTriggerMode("ON_SENSITIVE");

        assertThatThrownBy(() -> service().update(command))
                .hasMessageContaining("至少填写一个 Scope");
    }

    private ApplicationVerificationPolicyAdministrationService service() {
        return new ApplicationVerificationPolicyAdministrationService(tenantProvider, store);
    }

    private static ApplicationVerificationPolicyDefinition definition() {
        return new ApplicationVerificationPolicyDefinition(1L, "master", "master", true, "ALWAYS",
                Collections.emptySet(), Arrays.asList("TOTP", "SMS_OTP"), "TOTP", true,
                null, null, null);
    }
}
