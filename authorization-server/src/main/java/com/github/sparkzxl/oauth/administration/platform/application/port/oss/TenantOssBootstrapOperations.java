package com.github.sparkzxl.oauth.administration.platform.application.port.oss;

import com.github.sparkzxl.oauth.administration.platform.application.model.TenantOssBootstrapDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TenantOssBootstrapOptionsVO;

/**
 * 租户OSS授权持久化编排端口。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
public interface TenantOssBootstrapOperations {
    /**
     * 选项。
     *
     * @return 结果对象
     */
    TenantOssBootstrapOptionsVO options();

    /**
     * 预置。
     *
     * @param tenantId 租户ID
     * @param plan     计划参数
     * @return 受影响行数
     */
    int provision(String tenantId, TenantOssBootstrapDTO plan);
}
