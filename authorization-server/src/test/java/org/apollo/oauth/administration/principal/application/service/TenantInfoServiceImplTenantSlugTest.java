package org.apollo.oauth.administration.principal.application.service;

import org.apollo.oauth.administration.platform.application.service.TenantDataDeletionService;
import org.apollo.oauth.administration.platform.application.service.TenantOssBootstrapProvisioner;

import com.github.sparkzxl.core.support.ArgumentException;
import org.apollo.oauth.administration.authentication.application.service.TenantAuthPolicyProjectionProvider;
import org.apollo.oauth.administration.authentication.application.service.TenantLoginPolicyProvisioner;
import org.apollo.oauth.administration.authentication.application.service.TenantPasskeyRpConfigApplicationService;
import org.apollo.oauth.administration.authentication.application.port.AuthenticationFlowProvisioningPort;
import org.apollo.oauth.administration.principal.domain.repository.UserRepository;
import org.apollo.oauth.administration.principal.application.model.TenantInfoSaveDTO;
import org.apollo.oauth.administration.principal.application.model.TenantInfoUpdateDTO;
import org.apollo.oauth.administration.principal.domain.repository.TenantInfoRepository;
import org.apollo.oauth.administration.shared.application.port.RequestContextScope;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

/**
 * 租户标识格式约束的归属测试。
 *
 * <p>租户标识会被拼进交互页 URL，格式规则在「建租户 / 改租户」入口校验；页面地址解析器不再承担该职责，
 * 因此这里固定入口侧的 fail-closed 行为。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-11
 */
class TenantInfoServiceImplTenantSlugTest {

    private final TenantInfoServiceImpl service = new TenantInfoServiceImpl(
            mock(TenantInfoRepository.class),
            mock(UserRepository.class),
            mock(AuthenticationFlowProvisioningPort.class),
            mock(TenantLoginPolicyProvisioner.class),
            mock(TenantPasskeyRpConfigApplicationService.class),
            mock(TenantBootstrapPlanService.class),
            mock(TenantBootstrapPlanApplier.class),
            mock(TenantDataDeletionService.class),
            mock(TenantOssBootstrapProvisioner.class),
            mock(TenantAuthPolicyProjectionProvider.class),
            mock(RequestContextScope.class));

    @Test
    void bootstrapRejectsTenantIdThatIsNotAUrlSafeSlug() {
        ArgumentException exception = assertThrows(ArgumentException.class, () -> service.bootstrap(
                new TenantInfoSaveDTO().setName("Tenant A").setTenantId("tenant A/../x")));

        assertThat(exception.getMessage()).contains("租户ID");
    }

    @Test
    void updateRejectsTenantIdThatIsNotAUrlSafeSlug() {
        ArgumentException exception = assertThrows(ArgumentException.class, () -> service.updateById(
                new TenantInfoUpdateDTO().setId(1L).setTenantId("租户")));

        assertThat(exception.getMessage()).contains("租户ID");
    }
}
