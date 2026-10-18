package org.apollo.oauth.administration.shared.contract.token;

import java.util.Optional;

/**
 * token 策略同步读取边界。
 * <p>数据 owner: administration.oauth；consumer: IAM authorization。
 * 沿用现有仓储租户/应用可见性与事务一致性，不增加缓存。
 * 无配置行返回 empty，数据源异常直接传播；不得把异常转成 empty。
 */
public interface ApplicationTokenPolicyQuery {
    Optional<ApplicationTokenPolicySnapshot> findByAppId(String appId);
}
