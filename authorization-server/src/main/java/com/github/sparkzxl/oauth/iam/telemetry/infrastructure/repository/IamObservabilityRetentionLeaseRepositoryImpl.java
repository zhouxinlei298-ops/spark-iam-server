package com.github.sparkzxl.oauth.iam.telemetry.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.time.LocalDateTime;
import com.github.sparkzxl.oauth.iam.telemetry.domain.repository.IamObservabilityRetentionLeaseRepository;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.entity.IamObservabilityRetentionLease;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.mapper.IamObservabilityRetentionLeaseMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * IAM可观测性保留任务租约 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-03 16:19:02
 */
@Repository
public class IamObservabilityRetentionLeaseRepositoryImpl extends ServiceImpl<IamObservabilityRetentionLeaseMapper, IamObservabilityRetentionLease> implements IamObservabilityRetentionLeaseRepository {

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean tryAcquire(String lockName, String instanceId, LocalDateTime now, LocalDateTime lockedUntil) {
        return baseMapper.tryAcquire(lockName, instanceId, now, lockedUntil) == 1;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void release(String lockName, String instanceId, LocalDateTime now) {
        baseMapper.release(lockName, instanceId, now);
    }
}
