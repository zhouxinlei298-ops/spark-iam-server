package com.github.sparkzxl.oauth.administration.shared.contract.application;

import java.util.Optional;
import com.github.sparkzxl.oauth.administration.shared.domain.model.TenantFrontendBindingSnapshot;

/**
 * 租户交互前端绑定查询。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-10
 */
public interface TenantFrontendBindingQuery {

    /**
     * 查询租户绑定。
     *
     * @param tenantId 租户 ID
     * @param page     交互页
     * @return 绑定快照；未绑定为空
     */
    Optional<TenantFrontendBindingSnapshot> find(String tenantId, String page);
}
