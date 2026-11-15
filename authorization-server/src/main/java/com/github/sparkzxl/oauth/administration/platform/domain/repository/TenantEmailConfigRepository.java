package com.github.sparkzxl.oauth.administration.platform.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.TenantEmailConfig;

/**
 * <p>
 * 租户邮件配置 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:01:24
 */
public interface TenantEmailConfigRepository extends IService<TenantEmailConfig> {

    /**
     * 查询启用（按租户ID）。
     *
     * @param tenantId 租户ID
     * @return 处理结果
     */
    TenantEmailConfig findEnabledByTenantId(String tenantId);
}
