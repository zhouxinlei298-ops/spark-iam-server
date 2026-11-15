package com.github.sparkzxl.oauth.protection.application.model;

import java.util.List;

/**
 * 统一保护批量保存命令。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
public interface ProtectionBatchSaveCommand {

    /**
     * 获取批量保存的实体。
     *
     * @return 同类型业务实体列表
     */
    List<?> getEntities();

    /**
     * 获取批量保存的租户标识。
     *
     * @return 租户标识
     */
    String getTenantId();

    /**
     * 获取批量保存的主体类型。
     *
     * @return 保护主体类型
     */
    String getOwnerType();

    /**
     * 获取指定实体的字段写入计划。
     *
     * @param entity 批量中的业务实体
     * @return 字段写入计划
     */
    ProtectionWritePlan planFor(Object entity);
}
