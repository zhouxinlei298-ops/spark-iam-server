package com.github.sparkzxl.oauth.protection.application.model;

/**
 * 统一保护保存命令。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
public interface ProtectionSaveCommand {

    /**
     * 获取待保存的业务实体。
     *
     * @return 业务实体
     */
    Object getEntity();

    /**
     * 获取保存主体归属的租户标识。
     *
     * @return 租户标识
     */
    String getTenantId();

    /**
     * 获取保存主体的保护类型。
     *
     * @return 保护主体类型
     */
    String getOwnerType();

    /**
     * 获取保存主体的业务标识。
     *
     * @return 主体 ID
     */
    Long getOwnerId();
}
