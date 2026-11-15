package com.github.sparkzxl.oauth.administration.authentication.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantLoginPolicy;

/**
 * <p>
 * 租户登录策略仓储
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-26 22:24:00
 */
public interface TenantLoginPolicyRepository extends IService<TenantLoginPolicy> {

    /**
     * 查询租户当前启用的登录策略
     *
     * @param tenantId 租户 ID
     * @return 启用策略
     */
    Optional<TenantLoginPolicy> findActiveByTenantId(String tenantId);
}
