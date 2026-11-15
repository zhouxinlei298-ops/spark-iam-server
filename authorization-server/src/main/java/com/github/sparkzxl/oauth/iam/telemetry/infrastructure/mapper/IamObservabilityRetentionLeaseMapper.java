package com.github.sparkzxl.oauth.iam.telemetry.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.entity.IamObservabilityRetentionLease;

/**
 * <p>
 * IAM可观测性保留任务租约 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-03 16:19:02
 */
@Mapper
public interface IamObservabilityRetentionLeaseMapper extends BaseMapper<IamObservabilityRetentionLease> {

    /**
     * 以条件更新抢占租约：仅当未被持有或租约已过期时更新成功。
     *
     * <p>该表是全局单行租约，没有 {@code tenant_id} 列，必须跳过租户插件，
     * 否则会被追加不存在的租户条件。</p>
     *
     * @param lockName    租约名称
     * @param instanceId  当前实例标识
     * @param now         当前时间
     * @param lockedUntil 新租约到期时间
     * @return 更新行数，1 表示抢到租约
     */
    @InterceptorIgnore(tenantLine = "true")
    @Update("UPDATE sys_iam_event_retention_lease SET locked_by = #{instanceId}, "
            + "locked_until = #{lockedUntil}, updated_at = #{now} WHERE lock_name = #{lockName} "
            + "AND (locked_until IS NULL OR locked_until < #{now})")
    int tryAcquire(@Param("lockName") String lockName,
                   @Param("instanceId") String instanceId,
                   @Param("now") LocalDateTime now,
                   @Param("lockedUntil") LocalDateTime lockedUntil);

    /**
     * 释放由指定实例持有的租约。
     *
     * <p>需要把 {@code locked_by} 显式写回 NULL，因此使用 SQL 而非实体的字段策略，
     * 避免 null 字段被自动填充策略剔除。</p>
     *
     * @param lockName   租约名称
     * @param instanceId 持锁实例标识
     * @param now        当前时间
     * @return 更新行数
     */
    @InterceptorIgnore(tenantLine = "true")
    @Update("UPDATE sys_iam_event_retention_lease SET locked_by = NULL, locked_until = #{now}, "
            + "updated_at = #{now} WHERE lock_name = #{lockName} AND locked_by = #{instanceId}")
    int release(@Param("lockName") String lockName,
                @Param("instanceId") String instanceId,
                @Param("now") LocalDateTime now);
}
