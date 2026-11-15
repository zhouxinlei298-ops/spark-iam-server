package com.github.sparkzxl.oauth.administration.shared.contract.application;

import java.util.Optional;

/**
 * <p>
 * 按应用查询附加验证策略的宿主 Port。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 13:00:00
 */
public interface ApplicationVerificationPolicyQuery {

    /**
     * 查询租户内应用附加验证策略。
     *
     * @param tenantId 租户 ID
     * @param appId    应用或客户端 ID
     * @return 启用的策略快照
     */
    Optional<ApplicationVerificationPolicySnapshot> findActive(String tenantId, String appId);
}
