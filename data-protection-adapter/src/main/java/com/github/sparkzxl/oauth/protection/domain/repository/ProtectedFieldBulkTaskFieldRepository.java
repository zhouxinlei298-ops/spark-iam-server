package com.github.sparkzxl.oauth.protection.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.List;
import com.github.sparkzxl.oauth.protection.infrastructure.entity.ProtectedFieldBulkTaskField;

/**
 * 受保护字段批量任务字段进度仓储。
 *
 * @author zhouxinlei
 * @since 2026-10-13
 */
public interface ProtectedFieldBulkTaskFieldRepository extends IService<ProtectedFieldBulkTaskField> {

    /**
     * 查询任务全部字段进度。
     *
     * @param taskId 任务 ID
     * @return 字段进度列表
     */
    List<ProtectedFieldBulkTaskField> listByTaskId(String taskId);

    /**
     * 仅在任务字段不存在时插入初始进度。
     *
     * @param field 字段进度
     * @return 插入成功时返回 true，已存在时返回 false
     */
    boolean insertIfAbsent(ProtectedFieldBulkTaskField field);

    /**
     * 按乐观锁版本推进字段游标和批次令牌。
     *
     * @param taskId          任务 ID
     * @param ownerType       主体类型
     * @param fieldCode       字段编码
     * @param expectedVersion 预期版本
     * @param cursorRecordId  新游标
     * @param batchToken      批次令牌
     * @param completed       是否完成
     * @return 推进成功时返回 true
     */
    boolean advanceCursor(String taskId, String ownerType, String fieldCode, int expectedVersion,
                          long cursorRecordId, String batchToken, boolean completed);

    /**
     * 按乐观锁版本推进字段游标、完成标记、数据状态和计数事实。
     *
     * <p>计数为明细事实的绝对值，由调用方在读取当前行后计算，避免使用 SQL 自增拼接。
     * 版本冲突时返回 false，调用方必须回滚同一事务中的业务写入和投影变更。</p>
     *
     * @param taskId          任务 ID
     * @param ownerType       主体类型
     * @param fieldCode       字段编码
     * @param expectedVersion 预期版本
     * @param cursorRecordId  新游标
     * @param batchToken      批次令牌
     * @param completed       是否完成
     * @param dataState       字段数据状态
     * @param processedCount  已处理数
     * @param successCount    成功数
     * @param failureCount    失败数
     * @param isolationCount  隔离数
     * @return 推进成功时返回 true
     */
    boolean updateProgress(String taskId, String ownerType, String fieldCode, int expectedVersion,
                           long cursorRecordId, String batchToken, boolean completed, String dataState,
                           long processedCount, long successCount, long failureCount, long isolationCount);

    /**
     * 按乐观锁版本记录校验失败原因码，并将字段标记为 INVALID。
     *
     * @param taskId          任务 ID
     * @param ownerType       主体类型
     * @param fieldCode       字段编码
     * @param expectedVersion 预期版本
     * @param reasonCode      失败原因码
     * @return 更新成功时返回 true
     */
    boolean markVerificationFailure(String taskId, String ownerType, String fieldCode, int expectedVersion,
                                    String reasonCode);
}
