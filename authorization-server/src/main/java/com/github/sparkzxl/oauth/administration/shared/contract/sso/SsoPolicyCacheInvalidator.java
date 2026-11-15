package com.github.sparkzxl.oauth.administration.shared.contract.sso;

/**
 * SSO策略缓存Invalidator。
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
public interface SsoPolicyCacheInvalidator {

    /**
     * 清理。
     *
     * @param tenantId 租户ID
     */
    void evict(String tenantId);

    /**
     * 清理All。
     *
     */
    void evictAll();
}
