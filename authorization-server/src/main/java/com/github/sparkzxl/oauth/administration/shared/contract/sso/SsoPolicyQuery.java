package com.github.sparkzxl.oauth.administration.shared.contract.sso;

import java.util.Optional;

/**
 * sso 策略同步读取边界。
 * <p>数据 owner: administration.authentication；consumer: IAM authorization。
 * 沿用现有仓储租户/应用可见性与事务一致性，不增加缓存。
 * 无配置行返回 empty，数据源异常直接传播；不得把异常转成 empty。
 * @author zhouxinlei
 * @since 2026-10-23
 */
public interface SsoPolicyQuery {

    /**
     * 按租户查询 SSO 会话策略。
     *
     * @param tenantId 租户 ID
     * @return SSO 策略快照；未配置时为空
     */
    Optional<SsoPolicySnapshot> findByTenantId(String tenantId);
}
