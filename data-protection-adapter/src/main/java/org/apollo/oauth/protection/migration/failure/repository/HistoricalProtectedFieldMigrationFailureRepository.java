package org.apollo.oauth.protection.migration.failure.repository;

import java.util.List;
import org.apollo.oauth.protection.migration.failure.entity.HistoricalProtectedFieldMigrationFailure;

/**
 * 字段级迁移失败的持久化边界。
 *
 * @author zhouxinlei
 * @since 2026-09-08
 */
public interface HistoricalProtectedFieldMigrationFailureRepository {

    /**
     * 记录字段级迁移失败；同一字段重复失败时更新最近失败时间。
     *
     * @param ownerType 所有者类型参数
     * @param fieldCode 字段编码参数
     */
    void recordFailure(String ownerType, String fieldCode);

    /**
     * 字段本周期执行成功后关闭其未处理失败项。
     *
     * @param ownerType 所有者类型参数
     * @param fieldCode 字段编码参数
     */
    void resolve(String ownerType, String fieldCode);

    /**
     * 查询仍待处理的字段级失败项。
     *
     * @return 结果列表，无匹配记录时为空
     */
    List<HistoricalProtectedFieldMigrationFailure> listPending();
}
