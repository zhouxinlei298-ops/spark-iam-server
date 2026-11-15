package com.github.sparkzxl.oauth.administration.authentication.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantSsoPolicy;

/**
 * <p>
 * 租户SSO策略 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:01:24
 */
public interface TenantSsoPolicyRepository extends IService<TenantSsoPolicy> {

    /**
     * 查询（按租户ID）。
     *
     * @param tenantId 租户ID
     * @return 查询结果，可能为空
     */
    Optional<TenantSsoPolicy> findByTenantId(String tenantId);

}
