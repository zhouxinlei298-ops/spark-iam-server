package com.github.sparkzxl.oauth.bff.application.model;

import lombok.Data;

/**
 * <p>
 * 租户上下文请求
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-23 13:00
 */
@Data
public class TenantContextDTO {

    private String tenantId;

    /**
     * TenantContextDTO构造器。
     *
     */
    public TenantContextDTO() {
    }

    /**
     * TenantContextDTO构造器。
     *
     * @param tenantId 租户ID
     */
    public TenantContextDTO(String tenantId) {
        this.tenantId = tenantId;
    }
}
