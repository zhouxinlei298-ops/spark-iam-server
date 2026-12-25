package com.github.sparkzxl.oauth.administration.oauth.infrastructure.job;

import java.time.LocalDateTime;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ClientSecretJobLeaseRow;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ClientSecretJobLeaseMapper;

/**
 * <p>
 * 客户端密钥到期提醒任务租约协调器（0014 到期治理）
 * </p>
 *
 * <p>多实例只允许一个实例发送提醒；一个实例失败时由下一轮 lease 竞争接手。
 * 锁行落在通用任务锁表 {@code sys_iam_event_retention_lease}，以
 * {@code lock_name = client-secret-expiry-reminder} 与 telemetry 留存任务隔离。
 * 锁行可能尚未初始化：条件更新影响 0 行时尝试以唯一键兜底插入初始行
 * （插入即视为持锁；并发冲突说明另一实例刚建行且在租约期内）。</p>
 *
 * @author zhouxinlei
 * @since 2026-12-24
 */
@Component
public class ClientSecretJobLease {

    private static final String LOCK_NAME = "client-secret-expiry-reminder";

    private final ClientSecretJobLeaseMapper leaseMapper;

    /**
     * 创建租约协调器。
     *
     * @param leaseMapper 租约 Mapper
     */
    public ClientSecretJobLease(ClientSecretJobLeaseMapper leaseMapper) {
        this.leaseMapper = leaseMapper;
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
        if (leaseMapper.tryAcquire(LOCK_NAME, instanceId, now, lockedUntil) == 1) {
            return true;
        }
        // 锁行尚不存在：插入初始行即持锁；唯一键冲突说明另一实例刚建行且在租约期内。
        try {
            leaseMapper.insert(new ClientSecretJobLeaseRow()
                    .setLockName(LOCK_NAME)
                    .setLockedBy(instanceId)
                    .setLockedUntil(lockedUntil)
                    .setUpdatedAt(now));
            return true;
        } catch (DuplicateKeyException exception) {
            return false;
        }
    }

    /**
     * 释放由当前实例持有的租约。
     *
     * @param instanceId 当前实例标识
     * @param now        当前时间
     */
    public void release(String instanceId, LocalDateTime now) {
        leaseMapper.release(LOCK_NAME, instanceId, now);
    }
}
