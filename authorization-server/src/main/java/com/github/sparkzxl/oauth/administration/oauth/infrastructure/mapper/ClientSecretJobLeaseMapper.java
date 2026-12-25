package com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ClientSecretJobLeaseRow;

/**
 * <p>
 * 客户端密钥提醒任务租约 Mapper 接口
 * </p>
 *
 * <p>操作通用任务锁表 {@code sys_iam_event_retention_lease}，以 {@code lock_name} 命名空间隔离，
 * 与 telemetry 留存任务互不干扰；表已登记 {@code ignore-table}，无隐式租户条件。
 * 锁行的首次创建由协调器在条件更新失败后以唯一键兜底插入（见
 * {@code ClientSecretJobLease#tryAcquire}）。</p>
 *
 * @author zhouxinlei
 * @since 2026-12-24
 */
@Mapper
public interface ClientSecretJobLeaseMapper extends BaseMapper<ClientSecretJobLeaseRow> {

    /**
     * 以条件更新抢占租约：仅当未被持有或租约已过期时更新成功。
     *
     * @param lockName    租约名称
     * @param instanceId  当前实例标识
     * @param now         当前时间
     * @param lockedUntil 新租约到期时间
     * @return 更新行数，1 表示抢到租约
     */
    @Update("UPDATE sys_iam_event_retention_lease SET locked_by = #{instanceId}, "
            + "locked_until = #{lockedUntil}, updated_at = #{now} WHERE lock_name = #{lockName} "
            + "AND (locked_by IS NULL OR locked_until < #{now})")
    int tryAcquire(@Param("lockName") String lockName,
                   @Param("instanceId") String instanceId,
                   @Param("now") LocalDateTime now,
                   @Param("lockedUntil") LocalDateTime lockedUntil);

    /**
     * 释放由指定实例持有的租约：把 {@code locked_by} 显式写回 NULL，
     * 因此使用 SQL 而非实体字段策略，避免 null 字段被自动填充策略剔除。
     *
     * @param lockName   租约名称
     * @param instanceId 持锁实例标识
     * @param now        当前时间
     * @return 更新行数
     */
    @Update("UPDATE sys_iam_event_retention_lease SET locked_by = NULL, locked_until = #{now}, "
            + "updated_at = #{now} WHERE lock_name = #{lockName} AND locked_by = #{instanceId}")
    int release(@Param("lockName") String lockName,
                @Param("instanceId") String instanceId,
                @Param("now") LocalDateTime now);
}
