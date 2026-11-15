package com.github.sparkzxl.oauth.administration.oauth.infrastructure.adapter;

import java.util.Arrays;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationVerificationPolicyCommand;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationVerificationPolicyEntity;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationVerificationPolicyMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 应用Verification策略管理适配器测试。
 *
 * @author zhouxinlei
 * @since 2026-09-16
 */
class ApplicationVerificationPolicyAdministrationAdapterTest {

    private final ApplicationVerificationPolicyMapper mapper = mock(ApplicationVerificationPolicyMapper.class);

    @Test
    void saveInsertsTheNewPolicyWhenNoRowExists() {
        when(mapper.selectOne(any())).thenReturn(null);
        ApplicationVerificationPolicyCommand command = new ApplicationVerificationPolicyCommand();
        command.setAppId("master");
        command.setEnabled(true);
        command.setTriggerMode("ALWAYS");
        command.setAllowedVerificationMethods(Arrays.asList("TOTP", "SMS_OTP"));
        command.setDefaultVerificationMethod("TOTP");
        command.setUserChoiceAllowed(true);

        new ApplicationVerificationPolicyAdministrationAdapter(mapper).save("master", command);

        ArgumentCaptor<ApplicationVerificationPolicyEntity> captor =
                ArgumentCaptor.forClass(ApplicationVerificationPolicyEntity.class);
        verify(mapper).insert(captor.capture());
        ApplicationVerificationPolicyEntity entity = captor.getValue();
        assertThat(entity.getTenantId()).isEqualTo("master");
        assertThat(entity.getPolicyKind()).isEqualTo("TWO_FACTOR");
        assertThat(entity.getAllowedVerificationMethods()).isEqualTo("TOTP,SMS_OTP");
        assertThat(entity.getRememberDevice()).isFalse();
        assertThat(entity.getCreatedAt()).isNotNull();
    }
}
