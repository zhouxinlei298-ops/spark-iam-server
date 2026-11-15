package com.github.sparkzxl.oauth.iam.telemetry.infrastructure.job;

import java.time.LocalDateTime;
import com.github.sparkzxl.oauth.iam.telemetry.domain.repository.IamObservabilityRetentionLeaseRepository;
import org.springframework.stereotype.Component;

/**
 * <p>
 * IAM 可观测性事件留存租约协调器
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-04 09:45:00
 */
@Component
public class IamObservabilityRetentionLease {

    private static final String LOCK_NAME = "iam-observability-retention";

    private final IamObservabilityRetentionLeaseRepository retentionLeaseRepository;

    /**
     * 创建留存租约协调器。
     *
     * @param retentionLeaseRepository 留存租约仓储
     */
    public IamObservabilityRetentionLease(IamObservabilityRetentionLeaseRepository retentionLeaseRepository) {
        this.retentionLeaseRepository = retentionLeaseRepository;
    }

    /**
     * 获取尚未持有或已过期的租约。
     *
     * @param instanceId  当前实例标识
     * @param now         当前时间
     * @param lockedUntil 新租约到期时间
     * @return 是否成功获得租约
     */
    public boolean tryAcquire(String instanceId, LocalDateTime now, LocalDateTime lockedUntil) {
        return retentionLeaseRepository.tryAcquire(LOCK_NAME, instanceId, now, lockedUntil);
    }

    /**
     * 释放由当前实例持有的租约。
     *
     * @param instanceId 当前实例标识
     * @param now        当前时间
     */
    public void release(String instanceId, LocalDateTime now) {
        retentionLeaseRepository.release(LOCK_NAME, instanceId, now);
    }
}
