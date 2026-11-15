package com.github.sparkzxl.oauth.administration.oauth.infrastructure.adapter;

import java.util.Optional;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationVerificationPolicySnapshot;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationVerificationPolicyEntity;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationVerificationPolicyMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.when;

/**
 * 附加验证策略适配器测试。
 *
 * <p>未执行 0020 的环境没有 {@code sys_application_verification_policy} 表：配置缺失不能把整条授权
 * 变成 500，必须按"无策略"处理并留下告警。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-12
 */
@ExtendWith(MockitoExtension.class)
class ApplicationVerificationPolicyAdapterTest {

    @Mock
    private ApplicationVerificationPolicyMapper mapper;

    @Test
    void treatsMissingPolicyTableAsNoPolicyInsteadOfFailingTheAuthorization() {
        when(mapper.findActive("tenant-a", "master"))
                .thenThrow(new DataAccessResourceFailureException("table doesn't exist"));
        ApplicationVerificationPolicyAdapter adapter = new ApplicationVerificationPolicyAdapter(mapper);

        assertThatCode(() -> assertThat(adapter.findActive("tenant-a", "master")).isEmpty())
                .doesNotThrowAnyException();
    }

    @Test
    void carriesTargetAcrIntoTheSnapshotForHighAcrTriggering() {
        ApplicationVerificationPolicyEntity entity = new ApplicationVerificationPolicyEntity();
        entity.setTenantId("tenant-a");
        entity.setAppId("master");
        entity.setEnabled(Boolean.TRUE);
        entity.setTriggerMode("ON_HIGH_ACR");
        entity.setTriggerScopes("payments");
        entity.setAllowedVerificationMethods("TOTP,SMS_OTP");
        entity.setDefaultVerificationMethod("TOTP");
        entity.setTargetAcr("urn:spark-iam:acr:mfa");
        entity.setUserChoiceAllowed(Boolean.FALSE);
        when(mapper.findActive("tenant-a", "master")).thenReturn(entity);

        Optional<ApplicationVerificationPolicySnapshot> snapshot =
                new ApplicationVerificationPolicyAdapter(mapper).findActive("tenant-a", "master");

        assertThat(snapshot).isPresent();
        assertThat(snapshot.get().targetAcr()).isEqualTo("urn:spark-iam:acr:mfa");
        // 显式暴露用户选择开关，前端不再用"允许方法数 > 1"近似。
        assertThat(snapshot.get().userChoiceAllowed()).isFalse();
    }

    @Test
    void defaultsUserChoiceToAllowedWhenTheColumnIsAbsent() {
        ApplicationVerificationPolicyEntity entity = new ApplicationVerificationPolicyEntity();
        entity.setTenantId("tenant-a");
        entity.setAppId("master");
        entity.setEnabled(Boolean.TRUE);
        entity.setTriggerMode("ALWAYS");
        entity.setAllowedVerificationMethods("TOTP,SMS_OTP");
        entity.setDefaultVerificationMethod("TOTP");
        when(mapper.findActive("tenant-a", "master")).thenReturn(entity);

        Optional<ApplicationVerificationPolicySnapshot> snapshot =
                new ApplicationVerificationPolicyAdapter(mapper).findActive("tenant-a", "master");

        assertThat(snapshot).isPresent();
        assertThat(snapshot.get().userChoiceAllowed()).isTrue();
    }
}
