package com.github.sparkzxl.oauth.administration.platform.application.service;

import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.TenantOssDeletionOperations;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;


/**
 * 租户OSS授权用例入口，持久化实现由端口提供。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Component
@RequiredArgsConstructor
public class TenantOssDeletionProvisioner {
    private final TenantOssDeletionOperations operations;

    /**
     * 删除。
     *
     * @param tenantId 租户ID
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void delete(String tenantId) {
        operations.delete(tenantId);
    }
}
