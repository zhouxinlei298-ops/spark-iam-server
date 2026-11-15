package com.github.sparkzxl.oauth.administration.principal.infrastructure.job;

import com.github.sparkzxl.oauth.administration.principal.application.port.PublicPasswordResetCredentialRevoker;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.config.PublicPasswordResetRevocationProperties;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.PublicPasswordResetRevocation;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.repository.PublicPasswordResetRevocationTransactions;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.cache.PublicPasswordResetExecutionRegistry;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Optional;

/**
 * 单条撤销待办执行内核：Redis 登记协调、短事务认领、事务外撤销及有效认领确认。
 * 数据库认领版本仅保护待办状态，不能替代下游幂等与版本隔离。
 * 生产适配器不可用时不认领或消耗尝试预算。
 *
 * @author zhouxinlei
 * @since 2026-10-19
 */
@Component
public class PublicPasswordResetRevocationDispatcher {
    /**
     * 内部执行结果，不直接作为公开密码重置的完成响应。
      * @author zhouxinlei
      * @since 2026-10-23
     */
    public enum Outcome {DISABLED, NOT_CLAIMED, COMPLETED, RETRY, FAILED, STALE}

    private final PublicPasswordResetRevocationTransactions transactions;
    private final PublicPasswordResetCredentialRevoker revoker;
    private final PublicPasswordResetExecutionRegistry registry;
    private final boolean enabled;
    private final int maxAttempts;
    private final long leaseMillis;
    private final long retryMillis;

    /**
     * 装配独立事务组件、外部撤销端口与 Redis 登记；编排过程不持有事务。
     *
     * @param transactions 经 Spring 代理的撤销短事务组件
     * @param revoker 具备稳定幂等、版本隔离及超时保证的撤销适配
     * @param properties 启动时校验并固定的执行策略
     * @param registry Redis 执行登记与重试冷却组件
     */
    public PublicPasswordResetRevocationDispatcher(PublicPasswordResetRevocationTransactions transactions,
            PublicPasswordResetCredentialRevoker revoker, PublicPasswordResetRevocationProperties properties,
            PublicPasswordResetExecutionRegistry registry) {
        properties.validate();
        this.transactions = transactions;
        this.revoker = revoker;
        this.registry = registry;
        enabled = properties.isEnabled();
        maxAttempts = properties.getMaxAttempts();
        leaseMillis = properties.getLeaseSeconds() * 1000L;
        retryMillis = properties.getRetryDelaySeconds() * 1000L;
    }

    /**
     * 扫描及单条执行共用就绪门禁，关闭时不访问数据库或 Redis。
     *
     * @return 开关开启且真实适配器就绪时为 true
     */
    public boolean available() {
        return enabled && revoker.available();
    }

    /**
     * 处理一个可信待办键；调用者后续须提供有界扫描，不能从浏览器直接调用。
     * 任何已有事务均拒绝，防止把外部调用夹在改密事务中。
     *
     * @param tenant 已验证的租户标识
     * @param flow   固定流程 UUID
     * @return 本次执行结果，区分关闭、未认领、完成、重试、耗尽和认领失效
     */
    public Outcome dispatch(String tenant, String flow) {
        if (tenant == null || !tenant.matches("[A-Za-z0-9_-]{1,64}") || flow == null
                || !flow.matches("[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}")
                || TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalArgumentException("revocation dispatch requires a standalone trusted key");
        }
        if (!available()) {
            return Outcome.DISABLED;
        }
        Optional<String> registration = registry.register(tenant, flow, leaseMillis);
        if (!registration.isPresent()) {
            return Outcome.NOT_CLAIMED;
        }
        String owner = registration.get();
        PublicPasswordResetRevocation claim = transactions.claim(tenant, flow);
        if (claim == null) {
            registry.record(tenant, flow, owner, PublicPasswordResetExecutionRegistry.Result.RELEASE, retryMillis);
            return Outcome.NOT_CLAIMED;
        }
        if (claim.getCredentialGeneration() == null || claim.getCredentialGeneration() <= 1) {
            // 历史待办无原始世代证明，绝不调用撤销适配器或将当前用户世代补入。
            boolean failed = transactions.rejectUnboundGeneration(tenant, flow, claim.getClaimVersion());
            Outcome outcome = failed ? Outcome.FAILED : Outcome.STALE;
            record(tenant, flow, owner, outcome);
            return outcome;
        }
        try {
            // 不持有数据库事务；适配器必须自行保证有界超时、稳定操作幂等与凭据版本隔离。
            revoker.revoke(tenant, flow, claim.getSubjectId(), claim.getCredentialGeneration(), claim.getClaimVersion());
        } catch (RuntimeException unavailable) {
            boolean exhausted = claim.getAttemptCount() >= maxAttempts;
            boolean updated = transactions.fail(tenant, flow, claim.getClaimVersion(), exhausted);
            Outcome outcome = updated ? (exhausted ? Outcome.FAILED : Outcome.RETRY) : Outcome.STALE;
            record(tenant, flow, owner, outcome);
            return outcome;
        }
        boolean completed = transactions.complete(tenant, flow, claim.getClaimVersion());
        Outcome outcome = completed ? Outcome.COMPLETED : Outcome.STALE;
        record(tenant, flow, owner, outcome);
        return outcome;
    }

    private void record(String tenant, String flow, String owner, Outcome outcome) {
        PublicPasswordResetExecutionRegistry.Result result = outcome == Outcome.STALE
                ? PublicPasswordResetExecutionRegistry.Result.RELEASE
                : PublicPasswordResetExecutionRegistry.Result.valueOf(outcome.name());
        registry.record(tenant, flow, owner, result, retryMillis);
    }
}
