package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.github.sparkzxl.oauth.administration.platform.application.service.TenantDataDeletionService;
import com.github.sparkzxl.oauth.administration.platform.application.service.TenantOssBootstrapProvisioner;

import com.github.sparkzxl.core.support.ArgumentException;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantAuthPolicyProjectionProvider;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantLoginPolicyProvisioner;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantPasskeyRpConfigApplicationService;
import com.github.sparkzxl.oauth.administration.authentication.application.port.AuthenticationFlowProvisioningPort;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantInfoSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantInfoUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantInfoRepository;
import com.github.sparkzxl.oauth.administration.shared.application.port.RequestContextScope;
import com.github.sparkzxl.oauth.administration.shared.domain.service.RequestKeyDeriver;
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

    private final TenantInfoRepository tenantInfoRepository = mock(TenantInfoRepository.class);
    private final TenantInfoServiceImpl service = new TenantInfoServiceImpl(
            tenantInfoRepository,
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
                new TenantInfoSaveDTO().setName("Tenant A").setTenantId("tenant A/../x")
                        .setRequestKey(RequestKeyDeriver.normalize("6f0a1e59-2f9b-4c53-a2a1-8a3d0f6b7c11"))));

        assertThat(exception.getMessage()).contains("租户ID");
    }

    @Test
    void updateRejectsTenantIdThatIsNotAUrlSafeSlug() {
        ArgumentException exception = assertThrows(ArgumentException.class, () -> service.updateById(
                new TenantInfoUpdateDTO().setId(1L).setTenantId("租户")));

        assertThat(exception.getMessage()).contains("租户ID");
    }

    @Test
    void bootstrapNormalizesExplicitTenantIdToLowercaseSlug() {
        TenantInfoSaveDTO request = new TenantInfoSaveDTO()
                .setName("Tenant A")
                .setTenantId("  Tenant-A  ")
                .setRequestKey("6f0a1e59-2f9b-4c53-a2a1-8a3d0f6b7c11");

        org.springframework.test.util.ReflectionTestUtils.invokeMethod(service, "bootstrapCheck", request);

        assertThat(request.getTenantId()).isEqualTo("tenant-a");
        org.mockito.Mockito.verify(tenantInfoRepository).getByTenantId("tenant-a");
    }

    @Test
    void bootstrapRejectsReservedDerivedTenantNamespace() {
        TenantInfoSaveDTO request = new TenantInfoSaveDTO()
                .setName("Tenant A")
                .setTenantId("T-00000000000000000000000000000000")
                .setRequestKey("6f0a1e59-2f9b-4c53-a2a1-8a3d0f6b7c11");

        ArgumentException exception = assertThrows(ArgumentException.class, () ->
                org.springframework.test.util.ReflectionTestUtils.invokeMethod(service, "bootstrapCheck", request));

        assertThat(exception.getMessage()).contains("自动生成命名空间");
    }
}
