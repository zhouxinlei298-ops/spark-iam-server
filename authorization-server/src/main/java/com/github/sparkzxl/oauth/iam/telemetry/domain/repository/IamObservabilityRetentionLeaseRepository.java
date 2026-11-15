package com.github.sparkzxl.oauth.iam.telemetry.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.time.LocalDateTime;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.entity.IamObservabilityRetentionLease;

/**
 * <p>
 * IAM可观测性保留任务租约 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-03 16:19:02
 */
public interface IamObservabilityRetentionLeaseRepository extends IService<IamObservabilityRetentionLease> {

    /**
     * 抢占留存任务租约。
     *
     * @param lockName    租约名称
     * @param instanceId  当前实例标识
     * @param now         当前时间
     * @param lockedUntil 新租约到期时间
     * @return 是否成功获得租约
     */
    boolean tryAcquire(String lockName, String instanceId, LocalDateTime now, LocalDateTime lockedUntil);

    /**
     * 释放由当前实例持有的租约。
     *
     * @param lockName   租约名称
     * @param instanceId 当前实例标识
     * @param now        当前时间
     */
    void release(String lockName, String instanceId, LocalDateTime now);
}
