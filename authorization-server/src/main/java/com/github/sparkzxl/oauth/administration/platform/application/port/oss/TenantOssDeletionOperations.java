package com.github.sparkzxl.oauth.administration.platform.application.port.oss;


/**
 * 租户OSS授权持久化编排端口。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
public interface TenantOssDeletionOperations {
    /**
     * 删除。
     *
     * @param tenantId 租户ID
     */
    void delete(String tenantId);
}
