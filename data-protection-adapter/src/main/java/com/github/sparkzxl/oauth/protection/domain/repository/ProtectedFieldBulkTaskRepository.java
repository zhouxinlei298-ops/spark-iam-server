package com.github.sparkzxl.oauth.protection.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.time.LocalDateTime;
import java.util.List;
import com.github.sparkzxl.oauth.protection.infrastructure.entity.ProtectedFieldBulkTask;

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
     * 管理端按预期状态取消任务；终态同时释放活动互斥键和租约。
     *
     * @param taskId         任务 ID
     * @param expectedStatus 预期状态
     * @param finishedAt     结束时间
     * @return 取消成功时返回 true
     */
    boolean cancel(String taskId, String expectedStatus, LocalDateTime finishedAt);

    /**
     * 查询租约已过期或尚未认领的可恢复任务。
     *
     * @param now   当前时间
     * @param limit 最大数量
     * @return 可恢复任务
     */
    List<ProtectedFieldBulkTask> listRecoverable(LocalDateTime now, int limit);

    /**
     * 判断是否存在仍占用活动互斥键的任务。
     *
     * @param excludeTaskId 需要排除的任务 ID，允许为空
     * @return 存在其他活动任务时返回 true
     */
    boolean hasActiveTask(String excludeTaskId);

    /**
     * 查询指定租户最近一次创建的治理任务，用于推导切换范围内的数据状态摘要。
     *
     * @param tenantId 租户 ID
     * @return 最近创建的任务，不存在时返回 null
     */
    ProtectedFieldBulkTask findLatestTask(String tenantId);

    /**
     * 按明细事实修正任务汇总计数。
     *
     * @param taskId         任务 ID
     * @param totalCount     总数
     * @param successCount   成功数
     * @param failureCount   失败数
     * @param isolationCount 隔离数
     * @param finishedAt     结束时间，未结束时为空
     * @return 更新成功时返回 true
     */
    boolean updateSummary(String taskId, long totalCount, long successCount, long failureCount,
                          long isolationCount, LocalDateTime finishedAt);

    /**
     * 持有者结束任务；终态同时释放活动互斥键。
     *
     * @param taskId        任务 ID
     * @param ownerInstance 执行实例
     * @param lockToken     租约令牌
     * @param status        目标状态
     * @param finishedAt    结束时间
     * @return 结束成功时返回 true
     */
    boolean terminate(String taskId, String ownerInstance, String lockToken, String status,
                      LocalDateTime finishedAt);

    /**
     * 结束已确认切换的任务；要求当前状态为 {@code SWITCHING}，成功后释放活动互斥键。
     *
     * @param taskId     任务 ID
     * @param finishedAt 结束时间
     * @return 结束成功时返回 true
     */
    boolean completeConfirmedTask(String taskId, LocalDateTime finishedAt);
}
