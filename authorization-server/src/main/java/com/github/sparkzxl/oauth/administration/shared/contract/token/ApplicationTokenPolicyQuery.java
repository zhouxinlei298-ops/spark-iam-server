package com.github.sparkzxl.oauth.administration.shared.contract.token;

import java.util.Optional;

/**
 * token 策略同步读取边界。
 * <p>数据 owner: administration.oauth；consumer: IAM authorization。
 * 沿用现有仓储租户/应用可见性与事务一致性，不增加缓存。
 * 无配置行返回 empty，数据源异常直接传播；不得把异常转成 empty。
 * @author zhouxinlei
 * @since 2026-10-23
 */
public interface ApplicationTokenPolicyQuery {

    /**
     * 按应用查询 Token 策略。
     *
     * @param appId 应用 ID
     * @return Token 策略快照；未配置时为空
     */
    Optional<ApplicationTokenPolicySnapshot> findByAppId(String appId);
}
