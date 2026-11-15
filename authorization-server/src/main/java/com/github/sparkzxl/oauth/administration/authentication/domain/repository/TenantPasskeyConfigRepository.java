package com.github.sparkzxl.oauth.administration.authentication.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantPasskeyConfig;

/**
 * <p>
 * 租户PasskeyRP配置仓储
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
public interface TenantPasskeyConfigRepository extends IService<TenantPasskeyConfig> {

    /**
     * 按租户查询 RP 配置行
     *
     * @param tenantId 租户 ID
     * @return 配置行
     */
    Optional<TenantPasskeyConfig> findByTenantId(String tenantId);
}
