package com.github.sparkzxl.oauth.protection.application.port;

import java.util.Set;

/**
 * 业务补偿流程使用的保护投影生命周期端口。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
public interface ProtectedProjectionLifecycle {

    /**
     * 查询主体当前已有投影的字段。
     *
     * @param tenantId  租户 ID
     * @param ownerType 主体类型
     * @param ownerId   主体 ID
     * @return 字段编码集合
     */
    Set<String> findFieldCodes(String tenantId, String ownerType, Long ownerId);

    /**
     * 删除主体指定字段投影。
     *
     * @param tenantId   租户 ID
     * @param ownerType  主体类型
     * @param ownerId    主体 ID
     * @param fieldCodes 字段编码集合
     */
    void delete(String tenantId, String ownerType, Long ownerId, Set<String> fieldCodes);
}
