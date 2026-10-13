package org.apollo.oauth.protection.operation;

import java.util.Collection;
import java.util.List;

/**
 * spark-iam-server 业务侧唯一保护事务入口。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
public interface UserCenterProtectionOperations {

    <T> UserCenterWriteOutcome<T> save(Object entity, String tenantId, Long ownerId,
                                       ProtectionBusinessMutation<ProtectionSaveCommand, T> mutation);

    <T> UserCenterWriteOutcome<T> update(Object entity, String tenantId, Long ownerId,
                                         Collection<String> clearFieldCodes,
                                         ProtectionBusinessMutation<ProtectionUpdateCommand, T> mutation);

    <T> T delete(String tenantId, String ownerType, Long ownerId,
                 ProtectionBusinessMutation<ProtectionDeleteCommand, T> mutation);

    <T> UserCenterBatchWriteOutcome<T> saveBatch(List<?> entities, String tenantId,
                                                 ProtectionBusinessMutation<ProtectionBatchSaveCommand, T> mutation);

    /**
     * 清理指定主体的保护投影；DIRECT 模式下为空操作。
     *
     * @param tenantId  租户标识
     * @param ownerType 主体类型
     * @param ownerId   主体标识
     */
    void removeProtected(String tenantId, String ownerType, Long ownerId);
}
