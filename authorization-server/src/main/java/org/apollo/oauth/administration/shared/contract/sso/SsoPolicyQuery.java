package org.apollo.oauth.administration.shared.contract.sso;

import java.util.Optional;

/**
 * sso 策略同步读取边界。
 * <p>数据 owner: administration.authentication；consumer: IAM authorization。
 * 沿用现有仓储租户/应用可见性与事务一致性，不增加缓存。
 * 无配置行返回 empty，数据源异常直接传播；不得把异常转成 empty。
 */
public interface SsoPolicyQuery {
    Optional<SsoPolicySnapshot> findByTenantId(String tenantId);
}
