package org.apollo.oauth.protection.task.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.time.LocalDateTime;
import java.util.List;
import org.apollo.oauth.protection.task.infrastructure.entity.ProtectedFieldBulkTask;

/**
 * 受保护字段批量治理任务仓储。
 *
 * @author zhouxinlei
 * @since 2026-10-13
 */
public interface ProtectedFieldBulkTaskRepository extends IService<ProtectedFieldBulkTask> {

    /**
     * 仅在活动互斥键未被占用时创建任务。
     *
     * @param task 任务
     * @return 创建成功时返回 true
     */
    boolean createIfAbsent(ProtectedFieldBulkTask task);

    /**
     * 按任务 ID 查询。
     *
     * @param taskId 任务 ID
     * @return 任务，不存在时返回 null
     */
    ProtectedFieldBulkTask findByTaskId(String taskId);

    /**
     * 条件认领可恢复任务；租约未过期或状态不可认领时返回 false。
     *
     * @param taskId        任务 ID
     * @param ownerInstance 执行实例
     * @param lockToken     租约令牌
     * @param leaseUntil    租约到期时间
     * @return 认领成功时返回 true
     */
    boolean claim(String taskId, String ownerInstance, String lockToken, LocalDateTime leaseUntil);

    /**
     * 持有者且租约未过期时才允许续期。
     *
     * @param taskId        任务 ID
     * @param ownerInstance 执行实例
     * @param lockToken     租约令牌
     * @param leaseUntil    新租约到期时间
     * @return 续期成功时返回 true
     */
    boolean renewLease(String taskId, String ownerInstance, String lockToken, LocalDateTime leaseUntil);

    /**
     * 持有者释放租约并写入目标任务状态。
     *
     * @param taskId        任务 ID
     * @param ownerInstance 执行实例
     * @param lockToken     租约令牌
     * @param status        目标状态
     * @return 释放成功时返回 true
     */
    boolean releaseLease(String taskId, String ownerInstance, String lockToken, String status);

    /**
     * 按预期状态 CAS 更新任务状态。
     *
     * @param taskId         任务 ID
     * @param expectedStatus 预期状态
     * @param targetStatus   目标状态
     * @return 更新成功时返回 true
     */
    boolean updateStatus(String taskId, String expectedStatus, String targetStatus);

    /**
     * 查询租约已过期或尚未认领的可恢复任务。
     *
     * @param now   当前时间
     * @param limit 最大数量
     * @return 可恢复任务
     */
    List<ProtectedFieldBulkTask> listRecoverable(LocalDateTime now, int limit);
}
