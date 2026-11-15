package com.github.sparkzxl.oauth.protection.application.model;

/**
 * 统一保护删除命令。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
public interface ProtectionDeleteCommand {

    /**
     * 获取待删除主体的租户标识。
     *
     * @return 租户标识
     */
    String getTenantId();

    /**
     * 获取待删除主体的保护类型。
     *
     * @return 保护主体类型
     */
    String getOwnerType();

    /**
     * 获取待删除主体的业务标识。
     *
     * @return 主体 ID
     */
    Long getOwnerId();
}
