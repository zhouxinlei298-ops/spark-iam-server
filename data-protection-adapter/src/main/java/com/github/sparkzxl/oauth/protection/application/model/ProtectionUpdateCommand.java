package com.github.sparkzxl.oauth.protection.application.model;

/**
 * 统一保护更新命令。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
public interface ProtectionUpdateCommand {

    /**
     * 获取待更新的业务实体。
     *
     * @return 业务实体
     */
    Object getEntity();

    /**
     * 获取更新主体归属的租户标识。
     *
     * @return 租户标识
     */
    String getTenantId();

    /**
     * 获取更新主体的保护类型。
     *
     * @return 保护主体类型
     */
    String getOwnerType();

    /**
     * 获取更新主体的业务标识。
     *
     * @return 主体 ID
     */
    Long getOwnerId();

    /**
     * 获取本次更新的字段写入计划。
     *
     * @return 字段写入计划
     */
    ProtectionWritePlan getWritePlan();
}
