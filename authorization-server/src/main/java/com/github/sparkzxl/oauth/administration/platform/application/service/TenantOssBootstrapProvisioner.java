package com.github.sparkzxl.oauth.administration.platform.application.service;

import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.platform.application.model.TenantOssBootstrapDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TenantOssBootstrapOptionsVO;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.TenantOssBootstrapOperations;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 租户OSS授权用例入口，持久化实现由端口提供。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Component
@RequiredArgsConstructor
public class TenantOssBootstrapProvisioner {
    private final TenantOssBootstrapOperations operations;

    /**
     * 选项。
     *
     * @return 结果对象
     */
    public TenantOssBootstrapOptionsVO options() {
        return operations.options();
    }

    /**
     * 预置。
     *
     * @param tenantId 租户ID
     * @param plan     计划参数
     * @return 受影响行数
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public int provision(String tenantId, TenantOssBootstrapDTO plan) {
        return operations.provision(tenantId, plan);
    }
}
