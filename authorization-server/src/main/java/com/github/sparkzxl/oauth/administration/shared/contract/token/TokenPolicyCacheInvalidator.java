package com.github.sparkzxl.oauth.administration.shared.contract.token;

/**
 * 令牌策略缓存Invalidator。
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
public interface TokenPolicyCacheInvalidator {

    /**
     * 清理。
     *
     * @param appId 应用ID
     */
    void evict(String appId);

    /**
     * 清理All。
     *
     */
    void evictAll();
}
