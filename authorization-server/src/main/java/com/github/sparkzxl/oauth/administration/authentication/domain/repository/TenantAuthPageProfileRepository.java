package com.github.sparkzxl.oauth.administration.authentication.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantAuthPageProfile;

/**
 * <p>
 * 租户认证页品牌配置 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-30 17:44:03
 */
public interface TenantAuthPageProfileRepository extends IService<TenantAuthPageProfile> {

    /**
     * 按显式租户键查询品牌配置。
     *
     * @param tenantId 租户 ID
     * @return 品牌配置
     */
    Optional<TenantAuthPageProfile> findByTenantId(String tenantId);


}
