package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.github.sparkzxl.core.util.ArgumentAssert;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationEndpointVO;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 应用端点信息 服务实现类
 * </p>
 * <p>
 * 只做两件事：按应用解析租户归属并做跨租户拒绝，然后交给
 * {@link ApplicationProvisioningPolicy} 派生端点展示契约。不读库、不落库。
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-05-05
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ApplicationEndpointServiceImpl implements ApplicationEndpointService {

    private final ApplicationRepository applicationRepository;
    private final ApplicationProvisioningPolicy applicationProvisioningPolicy;
    private final CurrentTenantProvider currentTenantProvider;

    /**
     * {@inheritDoc}
     */
    @Override
    public ApplicationEndpointVO getByAppId(String appId) {
        Application application = applicationRepository.getByAppId(appId);
        assertTenantOwnership(application);
        return application == null ? null : applicationProvisioningPolicy.defaultEndpoint(application);
    }

    private void assertTenantOwnership(Application application) {
        if (application == null) {
            return;
        }
        String currentTenant = currentTenantProvider.currentTenantId();
        ArgumentAssert.notEmpty(currentTenant, "租户不能为空");
        if (!currentTenant.equals(application.getTenantId())) {
            throw new IllegalArgumentException("应用端点不属于当前租户");
        }
    }
}
