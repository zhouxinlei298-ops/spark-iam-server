package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.github.sparkzxl.cache.redis.RedisOps;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationSecurityPolicyRepository;
import com.github.sparkzxl.oauth.administration.authentication.application.port.AuthenticationAttemptAuditPort;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationSecurityPolicy;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.ClientAuthAttemptIdentifierTypeEnum;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.ClientAuthAttemptTypeEnum;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 基于应用安全策略的资源拥有者凭据失败防护。
 * </p>
 *
 * <p>策略从 {@code sys_application_security_policy} 读取；Redis 仅保存不可逆的租户、应用和凭据标识摘要。
 * 缺少策略或 Redis 不可用均失败关闭，避免密码认证在未受保护状态下继续执行。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-24 15:15:00
 */
@Slf4j
@Component
public class ApplicationCredentialAttemptProtector implements com.github.sparkzxl.oauth.administration.oauth.application.port.CredentialAttemptProtectionPort {

    private static final String PREFIX = CacheKeyDefinition.AUTHORIZATION_CACHE_PREFIX + "credential-attempt:";
    private static final DefaultRedisScript<Long> RECORD_FAILURE = new DefaultRedisScript<>(
            "if redis.call('EXISTS',KEYS[2])==1 then return -1 end; "
                    + "redis.call('ZREMRANGEBYSCORE',KEYS[1],0,tonumber(ARGV[1])-tonumber(ARGV[2])*1000); "
                    + "redis.call('ZADD',KEYS[1],ARGV[1],ARGV[3]); redis.call('EXPIRE',KEYS[1],tonumber(ARGV[2])); "
                    + "local n=redis.call('ZCARD',KEYS[1]); if n>=tonumber(ARGV[4]) then redis.call('SET',KEYS[2],'1','EX',tonumber(ARGV[5])); end; return n",
            Long.class);
    private static final DefaultRedisScript<Long> RECORD_SUCCESS = new DefaultRedisScript<>(
            "redis.call('DEL',KEYS[1]); redis.call('DEL',KEYS[2]); return 1", Long.class);

    private final ApplicationSecurityPolicyRepository policyRepository;
    private final RedisOps redisOps;
    private final AuthenticationAttemptAuditPort attemptRepository;

    /**
     * ApplicationCredentialAttemptProtector构造器。
     *
     * @param policyRepository  应用安全策略仓库
     * @param redisOps          Redis 操作封装，用于维护失败窗口与锁定状态
     * @param attemptRepository 认证尝试审计端口
     */
    public ApplicationCredentialAttemptProtector(ApplicationSecurityPolicyRepository policyRepository,
                                                 RedisOps redisOps,
                                                 AuthenticationAttemptAuditPort attemptRepository) {
        this.policyRepository = policyRepository;
        this.redisOps = redisOps;
        this.attemptRepository = attemptRepository;
    }

    /**
     * 解析一次应用策略并创建本次凭据认证的防护上下文。
     *
     * @param tenantId             可信客户端归属的租户
     * @param appId                可信客户端标识
     * @param credentialIdentifier 用户名等非秘密标识
     * @return 认证尝试防护上下文
     * @throws IllegalStateException 策略缺失或参数无效时抛出
     */
    public AttemptProtection resolve(String tenantId, String appId, String credentialIdentifier) {
        if (StringUtils.isAnyBlank(tenantId, appId, credentialIdentifier)) {
            throw new IllegalStateException("Trusted application credential context is required");
        }
        ApplicationSecurityPolicy policy = policyRepository.findByTenantIdAndAppId(tenantId, appId);
        if (policy == null || policy.getCredentialAuthMaxAttempts() == null || policy.getAttemptWindowSeconds() == null
                || policy.getLockDurationSeconds() == null) {
            throw new IllegalStateException("Application credential security policy is required");
        }
        return new AttemptProtection(policy, tenantId, appId, digest(tenantId + '\u0000' + appId + '\u0000'
                + credentialIdentifier.trim().toLowerCase(java.util.Locale.ROOT)));
    }

    /**
     * 本次认证的单一策略快照与 Redis 状态转换器。
     *
     * @author zhouxinlei
     * @since 2026-08-24
     */
    public class AttemptProtection implements com.github.sparkzxl.oauth.administration.oauth.application.port.CredentialAttemptProtectionPort.AttemptProtection {

        private final ApplicationSecurityPolicy policy;
        private final String tenantId;
        private final String appId;
        private final String target;

        private AttemptProtection(ApplicationSecurityPolicy policy, String tenantId, String appId, String target) {
            this.policy = policy;
            this.tenantId = tenantId;
            this.appId = appId;
            this.target = target;
        }

        /**
         * 判断当前凭据标识是否已锁定。
         *
         * @return 已锁定时返回 {@code true}
         * @throws IllegalStateException Redis 不可用时抛出
         */
        public boolean isLocked() {
            try {
                return redisOps.getStringRedisTemplate().hasKey(lockKey(target));
            } catch (RuntimeException exception) {
                throw new IllegalStateException("Credential attempt protection is unavailable", exception);
            }
        }

        /**
         * 获取锁定剩余时间。
         *
         * @return 剩余秒数；未锁定或状态未知时为 0
         */
        @Override
        public long lockRemainingSeconds() {
            try {
                Long timeout = redisOps.getStringRedisTemplate()
                        .getExpire(lockKey(target), TimeUnit.SECONDS);
                return timeout == null || timeout < 0 ? 0L : timeout;
            } catch (RuntimeException exception) {
                throw new IllegalStateException("Credential attempt protection is unavailable", exception);
            }
        }

        /**
         * 原子记录一次凭据失败并在达到应用阈值时锁定。
         *
         * @throws IllegalStateException Redis 状态转换失败时抛出
         */
        public void recordFailure() {
            try {
                int window = positive(policy.getAttemptWindowSeconds());
                int lock = positive(policy.getLockDurationSeconds());
                Long result = redisOps.getStringRedisTemplate().execute(RECORD_FAILURE,
                        Arrays.asList(windowKey(target), lockKey(target)), String.valueOf(Instant.now().toEpochMilli()),
                        String.valueOf(window), UUID.randomUUID().toString(),
                        String.valueOf(positive(policy.getCredentialAuthMaxAttempts())), String.valueOf(lock));
                requireRecorded(result);
                if (result >= positive(policy.getCredentialAuthMaxAttempts())) {
                    log.warn("Resource owner credential locked | tenantId={}, appId={}, targetHash={}, "
                                    + "lockDurationSeconds={}, lockedUntilEpochMilli={}",
                            tenantId, appId, target, lock,
                            Instant.now().plusSeconds(lock).toEpochMilli());
                }
                audit(false);
            } catch (RuntimeException exception) {
                throw new IllegalStateException("Credential attempt protection is unavailable", exception);
            }
        }

        /**
         * 原子清除本凭据标识的失败窗口和锁定状态。
         *
         * @throws IllegalStateException Redis 状态转换失败时抛出
         */
        public void recordSuccess() {
            try {
                Long result = redisOps.getStringRedisTemplate().execute(RECORD_SUCCESS,
                        Arrays.asList(windowKey(target), lockKey(target)));
                requireRecorded(result);
                audit(true);
            } catch (RuntimeException exception) {
                throw new IllegalStateException("Credential attempt protection is unavailable", exception);
            }
        }

        private void audit(boolean success) {
            try {
                attemptRepository.record(tenantId, appId, target, ClientAuthAttemptIdentifierTypeEnum.USERNAME_HASH.getCode(),
                    ClientAuthAttemptTypeEnum.RESOURCE_OWNER_CREDENTIAL.getCode(), success);
            } catch (RuntimeException exception) {
                // 审计写入不影响已完成的 Redis 安全状态转换。
                log.warn("Failed to save credential attempt history for appId [{}]", appId, exception);
            }
        }
    }

    private void requireRecorded(Long result) {
        if (result == null) {
            throw new IllegalStateException("Credential attempt protection did not confirm the write");
        }
    }

    // 同一脚本多键必须落在同一 Cluster slot，统一以凭据摘要作 hash tag。
    private String windowKey(String target) {
        return PREFIX + "{" + target + "}:window";
    }

    private String lockKey(String target) {
        return PREFIX + "{" + target + "}:lock";
    }

    private int positive(Integer value) {
        return value == null ? 0 : Math.max(1, value);
    }

    private String digest(String value) {
        try {
            return Base64.getUrlEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException("SHA-256 is required", exception);
        }
    }
}
