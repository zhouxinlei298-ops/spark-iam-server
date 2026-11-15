package com.github.sparkzxl.oauth.administration.shared.contract.application;

import java.util.Optional;
import com.github.sparkzxl.oauth.sharedkernel.application.ApplicationId;

/**
 * <p>
 * 租户登录策略查询契约
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-26 22:24:00
 */
public interface TenantLoginPolicyQuery {

    /**
     * 按可信应用 ID 查询租户登录策略快照
     *
     * @param applicationId 应用 ID
     * @return 登录策略快照
     */
    Optional<LoginPolicySnapshot> findByApplicationId(ApplicationId applicationId);
}
