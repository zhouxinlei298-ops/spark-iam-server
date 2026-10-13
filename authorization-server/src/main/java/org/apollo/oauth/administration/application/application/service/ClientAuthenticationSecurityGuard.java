package org.apollo.oauth.administration.application.application.service;

import com.github.sparkzxl.cache.redis.RedisOps;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.application.domain.repository.ApplicationSecurityPolicyRepository;
import org.apollo.oauth.administration.application.domain.repository.ClientAuthAttemptRepository;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationSecurityPolicy;
import org.apollo.oauth.administration.application.infrastructure.entity.ClientAuthAttempt;
import org.apollo.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.apollo.oauth.administration.shared.domain.constant.enums.ClientAuthAttemptIdentifierTypeEnum;
import org.apollo.oauth.administration.shared.domain.constant.enums.ClientAuthAttemptTypeEnum;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

/**
 * Redis-backed client-authentication circuit breaker. Redis availability is a
 * security dependency whenever an application has a protection policy.
 *
 * <p>策略行（{@code sys_application_security_policy}）在一次客户端认证尝试里只解析一次：
 * {@link #allows(String, String, String)} 加载策略并返回携带该策略的 {@link ClientAuthDecision}，
 * 后续 {@link #recordFailure(ClientAuthDecision)} / {@link #reset(ClientAuthDecision)} 复用同一份策略，
 * 不再各自回查仓储。这样既减少同表重复读取，又保证"锁定判定所用的阈值"与"记账用的阈值"完全一致。</p>
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
@Slf4j
@Component
public class ClientAuthenticationSecurityGuard {

    private static final String PREFIX = CacheKeyDefinition.AUTHORIZATION_CACHE_PREFIX + "client-auth:";
    private static final DefaultRedisScript<Long> RECORD_FAILURE = script();

    private final ApplicationSecurityPolicyRepository policyRepository;
    private final RedisOps redisOps;
    private final ClientAuthAttemptRepository attemptRepository;
    private final ApplicationSecurityPolicyValidator validator;

    /**
     * ClientAuthenticationSecurityGuard构造器。
     *
     * @param policyRepository  策略Repository参数
     * @param redisOps          redisOps参数
     * @param attemptRepository 尝试Repository参数
     * @param objectMapper      objectMapper参数
     */
    public ClientAuthenticationSecurityGuard(ApplicationSecurityPolicyRepository policyRepository,
                                             RedisOps redisOps,
                                             ClientAuthAttemptRepository attemptRepository,
                                             com.fasterxml.jackson.databind.ObjectMapper objectMapper) {
        this.policyRepository = policyRepository;
        this.redisOps = redisOps;
        this.attemptRepository = attemptRepository;
        this.validator = new ApplicationSecurityPolicyValidator(objectMapper);
    }

    /**
     * 允许。
     *
     * @param tenantId 租户ID
     * @param appId    应用ID
     * @param clientIp 客户端Ip参数
     * @return 处理结果
     */
    public ClientAuthDecision allows(String tenantId, String appId, String clientIp) {
        ApplicationSecurityPolicy policy = policy(tenantId, appId);
        if (policy == null) {
            return ClientAuthDecision.allowed(tenantId, appId, null);
        }
        if (isIpRejected(policy, clientIp)) {
            return ClientAuthDecision.denied(tenantId, appId, policy);
        }
        return redisOps.getStringRedisTemplate().hasKey(lockKey(tenantId, appId))
                ? ClientAuthDecision.denied(tenantId, appId, policy)
                : ClientAuthDecision.allowed(tenantId, appId, policy);
    }

    /**
     * 记录一次客户端认证失败并复用判定阶段已加载的策略。
     *
     * @param decision {@link #allows(String, String, String)} 返回的判定结果
     * @throws IllegalStateException Redis 状态转换失败时抛出
     */
    public void recordFailure(ClientAuthDecision decision) {
        requireDecision(decision);
        ApplicationSecurityPolicy policy = decision.policy;
        if (policy == null) {
            return;
        }
        String tenantId = decision.tenantId;
        String appId = decision.appId;
        try {
            Long result = redisOps.getStringRedisTemplate().execute(RECORD_FAILURE,
                    java.util.Arrays.asList(windowKey(tenantId, appId), lockKey(tenantId, appId)),
                    String.valueOf(Instant.now().toEpochMilli()),
                    String.valueOf(policy.getAttemptWindowSeconds() * 1000L),
                    UUID.randomUUID().toString(),
                    String.valueOf(policy.getClientAuthMaxAttempts()),
                    String.valueOf(policy.getLockDurationSeconds()));
            ArgumentAssert.notNull(result, "Redis认证失败计数结果为空");
            audit(tenantId, appId, false);
        } catch (RuntimeException exception) {
            throw new IllegalStateException("客户端认证防护Redis不可用", exception);
        }
    }

    /**
     * 客户端认证成功后重置计数并复用判定阶段已加载的策略。
     *
     * @param decision {@link #allows(String, String, String)} 返回的判定结果
     * @throws IllegalStateException Redis 状态转换失败时抛出
     */
    public void reset(ClientAuthDecision decision) {
        requireDecision(decision);
        ApplicationSecurityPolicy policy = decision.policy;
        if (policy == null) {
            return;
        }
        String tenantId = decision.tenantId;
        String appId = decision.appId;
        try {
            redisOps.del(windowKey(tenantId, appId));
            audit(tenantId, appId, true);
        } catch (RuntimeException exception) {
            throw new IllegalStateException("客户端认证防护Redis不可用", exception);
        }
    }

    /**
     * 解锁。
     *
     * @param tenantId 租户ID
     * @param appId    应用ID
     */
    public void unlock(String tenantId, String appId) {
        try {
            redisOps.del(windowKey(tenantId, appId));
            redisOps.del(lockKey(tenantId, appId));
        } catch (RuntimeException exception) {
            throw new IllegalStateException("客户端认证防护Redis不可用", exception);
        }
    }

    private void audit(String tenantId, String appId, boolean success) {
        try {
            attemptRepository.saveAuditAttempt(new ClientAuthAttempt().setTenantId(tenantId).setAppId(appId)
                    .setIdentifier(appId).setIdentifierType(ClientAuthAttemptIdentifierTypeEnum.CLIENT_ID.getCode())
                    .setAttemptType(ClientAuthAttemptTypeEnum.CLIENT_AUTH.getCode())
                    .setSuccess(success).setOccurredAt(LocalDateTime.now()));
        } catch (RuntimeException exception) {
            // 尝试历史不能削弱 Redis 锁定决策。
            log.warn("Failed to save client authentication attempt history for appId [{}]", appId, exception);
        }
    }

    private ApplicationSecurityPolicy policy(String tenantId, String appId) {
        return StringUtils.isAnyBlank(tenantId, appId) ? null : policyRepository.findByTenantIdAndAppId(tenantId, appId);
    }

    private static void requireDecision(ClientAuthDecision decision) {
        if (decision == null) {
            throw new IllegalArgumentException("client authentication decision must not be null");
        }
    }

    /**
     * 一次客户端认证尝试的判定结果：是否放行 + 判定阶段已加载的策略快照。
     *
     * <p>策略由 {@link #allows(String, String, String)} 解析一次后随本对象传递，
     * 记账与重置阶段直接复用，避免同一请求内重复读取策略行；策略为空表示该应用未配置防护策略。</p>
     *
     * @author zhouxinlei
     * @since 2026-07-26
     */
    public static final class ClientAuthDecision {

        private final String tenantId;
        private final String appId;
        private final boolean allowed;
        private final ApplicationSecurityPolicy policy;

        private ClientAuthDecision(String tenantId, String appId, boolean allowed, ApplicationSecurityPolicy policy) {
            this.tenantId = tenantId;
            this.appId = appId;
            this.allowed = allowed;
            this.policy = policy;
        }

        /**
         * 构造放行判定（供本类与测试使用）。
         *
         * @param tenantId 租户
         * @param appId    应用
         * @param policy   判定阶段加载的策略，未配置防护策略时为 {@code null}
         * @return 判定结果
         */
        public static ClientAuthDecision allowed(String tenantId, String appId, ApplicationSecurityPolicy policy) {
            return new ClientAuthDecision(tenantId, appId, true, policy);
        }

        /**
         * 构造拒绝判定（供本类与测试使用）。
         *
         * @param tenantId 租户
         * @param appId    应用
         * @param policy   判定阶段加载的策略，未配置防护策略时为 {@code null}
         * @return 判定结果
         */
        public static ClientAuthDecision denied(String tenantId, String appId, ApplicationSecurityPolicy policy) {
            return new ClientAuthDecision(tenantId, appId, false, policy);
        }

        /**
         * @return 允许本次客户端认证时返回 {@code true}
         */
        public boolean allowed() {
            return allowed;
        }
    }

    private boolean isIpRejected(ApplicationSecurityPolicy policy, String clientIp) {
        java.util.List<String> blocked = validator.parseCidrs(policy.getIpBlocklist(), "IP黑名单");
        if (CidrMatcher.matchesAny(clientIp, blocked)) {
            return true;
        }
        java.util.List<String> allowed = validator.parseCidrs(policy.getIpAllowlist(), "IP白名单");
        return !allowed.isEmpty() && !CidrMatcher.matchesAny(clientIp, allowed);
    }

    private String windowKey(String tenantId, String appId) {
        return PREFIX + tenantId + ":" + appId + ":client-id:" + appId + ":window";
    }

    private String lockKey(String tenantId, String appId) {
        return PREFIX + tenantId + ":" + appId + ":client-id:" + appId + ":lock";
    }

    private static DefaultRedisScript<Long> script() {
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setResultType(Long.class);
        script.setScriptText("if redis.call('EXISTS', KEYS[2]) == 1 then return -1 end; "
                + "redis.call('ZREMRANGEBYSCORE', KEYS[1], 0, tonumber(ARGV[1]) - tonumber(ARGV[2])); "
                + "redis.call('ZADD', KEYS[1], ARGV[1], ARGV[3]); "
                + "local count = redis.call('ZCARD', KEYS[1]); "
                + "redis.call('PEXPIRE', KEYS[1], tonumber(ARGV[2])); "
                + "if count >= tonumber(ARGV[4]) then redis.call('SET', KEYS[2], '1', 'EX', tonumber(ARGV[5])); end; "
                + "return count;");
        return script;
    }
}
