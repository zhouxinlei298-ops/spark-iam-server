package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import java.time.Clock;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.config.PublicPasswordResetRevocationProperties;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.PublicPasswordResetRevocation;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.PublicPasswordResetRevocationMapper;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 撤销待办的独立短事务，认领与结果写入均经 Spring 事务代理。
 * 外部撤销与 Redis 登记由编排器执行，不进入这些事务。
 *
 * @author zhouxinlei
 * @since 2026-10-20
 */
@Repository
public class PublicPasswordResetRevocationTransactions {
    private final PublicPasswordResetRevocationMapper mapper;
    private final Clock clock;
    private final int maxAttempts;
    private final long leaseMillis;
    private final long retryMillis;

    /**
     * 装配同库 Mapper、UTC 时钟并固定有界执行策略。
     *
     * @param mapper 同库撤销待办 Mapper
     * @param properties 启动时绑定的执行策略
     * @param clock 统一 UTC 时钟，用于租约和退避比较
     */
    public PublicPasswordResetRevocationTransactions(PublicPasswordResetRevocationMapper mapper,
            PublicPasswordResetRevocationProperties properties,
            @Qualifier("publicPasswordResetRevocationClock") Clock clock) {
        properties.validate();
        this.mapper = mapper;
        this.clock = clock;
        maxAttempts = properties.getMaxAttempts();
        leaseMillis = properties.getLeaseSeconds() * 1000L;
        retryMillis = properties.getRetryDelaySeconds() * 1000L;
    }

    /**
     * 原子认领并读取自己的版本，最后一次宕机耗尽时转为人工处理状态。
     *
     * @param tenant 已验证的租户标识
     * @param flow 固定流程 UUID
     * @return 本次认领的待办；无可执行待办时为 null
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW,
            timeoutString = "#{@publicPasswordResetRevocationProperties.transactionTimeoutSeconds}", rollbackFor = Exception.class)
    public PublicPasswordResetRevocation claim(String tenant, String flow) {
        long now = clock.millis();
        mapper.exhaust(tenant, flow, now, maxAttempts);
        if (mapper.claim(tenant, flow, now, Math.addExact(now, leaseMillis), maxAttempts) != 1) {
            return null;
        }
        // 同一事务持有认领更新的行锁，读取本次版本，避免使用认领前快照。
        PublicPasswordResetRevocation row = mapper.find(tenant, flow);
        if (row == null || !"PROCESSING".equals(row.getStatus()) || row.getSubjectId() == null
                || row.getSubjectId() <= 0 || row.getCredentialVersion() <= 0) {
            throw new IllegalStateException("invalid persisted revocation binding");
        }
        return row;
    }

    /**
     * 仅当前未过期认领可确认完成。
     *
     * @param tenant 已验证的租户标识
     * @param flow 固定流程 UUID
     * @param version 本次认领版本
     * @return 成功持久化完成时为 true；过期或认领失效时为 false
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW,
            timeoutString = "#{@publicPasswordResetRevocationProperties.transactionTimeoutSeconds}", rollbackFor = Exception.class)
    public boolean complete(String tenant, String flow, long version) {
        return mapper.complete(tenant, flow, version, clock.millis()) == 1;
    }

    /**
     * 仅当前未过期认领可持久化固定失败分类与重试时间，不保存异常正文。
     *
     * @param tenant 已验证的租户标识
     * @param flow 固定流程 UUID
     * @param version 本次认领版本
     * @param exhausted 本次是否已经耗尽累计尝试次数
     * @return 成功持久化失败结果时为 true；过期或认领失效时为 false
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW,
            timeoutString = "#{@publicPasswordResetRevocationProperties.transactionTimeoutSeconds}", rollbackFor = Exception.class)
    public boolean fail(String tenant, String flow, long version, boolean exhausted) {
        long now = clock.millis();
        return mapper.fail(tenant, flow, version, now, Math.addExact(now, retryMillis),
                exhausted ? "FAILED" : "RETRY", exhausted ? "EXHAUSTED" : "RETRYABLE") == 1;
    }
    /**
     * 缺少原始世代的历史待办终止自动执行，不读取当前用户或回填世代。
     *
     * @param tenant 已验证的租户标识
     * @param flow 固定流程 UUID
     * @param version 本次有效认领版本
     * @return 有效认领写入 FAILED 时返回 true，认领已失效时返回 false
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW,
            timeoutString = "#{@publicPasswordResetRevocationProperties.transactionTimeoutSeconds}", rollbackFor = Exception.class)
    public boolean rejectUnboundGeneration(String tenant, String flow, long version) {
        long now = clock.millis();
        return mapper.fail(tenant, flow, version, now, now, "FAILED", "MISSING_GENERATION") == 1;
    }

}
