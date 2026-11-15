package com.github.sparkzxl.oauth.administration.platform.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.TenantInteractionFrontend;

/**
 * 租户交互页前端绑定仓储。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-10
 */
public interface TenantInteractionFrontendRepository extends IService<TenantInteractionFrontend> {

    /**
     * 按租户查询绑定。
     *
     * @param tenantId 租户 ID
     * @return 绑定行
     */
    Optional<TenantInteractionFrontend> findByTenantId(String tenantId);
}
