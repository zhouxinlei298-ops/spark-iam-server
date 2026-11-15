package com.github.sparkzxl.oauth.protection.application.port;

import java.util.Collection;
import java.util.List;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionBatchSaveCommand;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionBusinessMutation;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionDeleteCommand;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionSaveCommand;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionUpdateCommand;
import com.github.sparkzxl.oauth.protection.application.model.UserCenterBatchWriteOutcome;
import com.github.sparkzxl.oauth.protection.application.model.UserCenterWriteOutcome;

/**
 * spark-iam-server 业务侧唯一保护事务入口。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
public interface UserCenterProtectionOperations {

    /**
     * 在保护事务中保存业务实体。
     *
     * @param entity   业务实体
     * @param tenantId 租户标识
     * @param ownerId  主体 ID
     * @param mutation 业务写操作
     * @param <T>      业务写操作返回类型
     * @return 业务结果和保护后的脱敏值
     */
    <T> UserCenterWriteOutcome<T> save(Object entity, String tenantId, Long ownerId,
                                       ProtectionBusinessMutation<ProtectionSaveCommand, T> mutation);

    /**
     * 在保护事务中更新业务实体。
     *
     * @param entity          业务实体
     * @param tenantId        租户标识
     * @param ownerId         主体 ID
     * @param clearFieldCodes 需要显式清除的字段编码
     * @param mutation        业务写操作
     * @param <T>             业务写操作返回类型
     * @return 业务结果和保护后的脱敏值
     */
    <T> UserCenterWriteOutcome<T> update(Object entity, String tenantId, Long ownerId,
                                         Collection<String> clearFieldCodes,
                                         ProtectionBusinessMutation<ProtectionUpdateCommand, T> mutation);

    /**
     * 在保护事务中删除业务主体。
     *
     * @param tenantId  租户标识
     * @param ownerType 保护主体类型
     * @param ownerId   主体 ID
     * @param mutation  业务写操作
     * @param <T>       业务写操作返回类型
     * @return 业务写操作结果
     */
    <T> T delete(String tenantId, String ownerType, Long ownerId,
                 ProtectionBusinessMutation<ProtectionDeleteCommand, T> mutation);

    /**
     * 在保护事务中批量保存同类型业务实体。
     *
     * @param entities 同类型业务实体列表
     * @param tenantId 租户标识
     * @param mutation 业务写操作
     * @param <T>      业务写操作返回类型
     * @return 业务结果和批量完成状态
     */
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
