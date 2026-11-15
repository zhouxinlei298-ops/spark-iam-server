package com.github.sparkzxl.oauth.administration.principal.infrastructure.cache;

import com.github.sparkzxl.cache.redis.RedisOps;
import java.util.Collections;
import java.util.Optional;
import java.util.UUID;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

/**
 * 撤销执行的 Redis 临时登记：原子登记、重试冷却及终态抑制。
 * 仅用于协调，丢失后由持久化待办恢复；不能据此向浏览器宣告撤销完成。
 * Redis 异常向上抛出，不回退为无登记执行；旧执行者不能修改新登记。
 *
 * @author zhouxinlei
 * @since 2026-10-20
 */
@Component
public class PublicPasswordResetExecutionRegistry {
    private static final String PREFIX = CacheKeyDefinition.AUTHORIZATION_CACHE_PREFIX + "public-reset-execution:";
    private static final long TERMINAL_TTL_MILLIS = 300_000L;
    private static final DefaultRedisScript<Long> REGISTER = new DefaultRedisScript<>(
            "if redis.call('exists', KEYS[1]) == 1 then return 0 end "
                    + "redis.call('psetex', KEYS[1], ARGV[2], ARGV[1]); return 1", Long.class);
    private static final DefaultRedisScript<Long> RECORD = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) ~= ARGV[1] then return 0 end "
                    + "if ARGV[2] == 'RELEASE' then redis.call('del', KEYS[1]) "
                    + "else redis.call('psetex', KEYS[1], ARGV[3], ARGV[2]) end; return 1", Long.class);

    /**
     * 临时登记状态；终态仍以数据库确认结果为准。
     *
      * @author zhouxinlei
      * @since 2026-10-23
     */
    public enum Result {RETRY, COMPLETED, FAILED, RELEASE}

    private final RedisOps redisOps;

    /**
     * 复用项目 Redis 访问组件。
     *
     * @param redisOps 项目统一 Redis 访问组件
     */
    public PublicPasswordResetExecutionRegistry(RedisOps redisOps) {
        this.redisOps = redisOps;
    }

    /**
     * 登记本次执行，不延期已有登记，不在 Redis 中保存账号、密码或凭据。
     *
     * @param tenant 已验证的租户标识
     * @param flow 固定流程 UUID
     * @param leaseMillis 处理中登记有效期，5 至 300 秒，以毫秒计
     * @return 新登记的随机持有者标识；已有有效登记时为空
     */
    public Optional<String> register(String tenant, String flow, long leaseMillis) {
        if (leaseMillis < 5_000L || leaseMillis > 300_000L) {
            throw new IllegalArgumentException("invalid revocation registration lease");
        }
        String owner = UUID.randomUUID().toString();
        Long registered = redisOps.getStringRedisTemplate().execute(REGISTER,
                Collections.singletonList(key(tenant, flow)), "PROCESSING:" + owner, Long.toString(leaseMillis));
        if (registered == null) {
            throw new IllegalStateException("unknown revocation registration result");
        }
        return Long.valueOf(1).equals(registered) ? Optional.of(owner) : Optional.empty();
    }

    /**
     * 仅持有者可原子记录结果；重试登记冷却后过期，终态登记五分钟后过期。
     * 未认领或认领失效时释放自己的登记；过期执行者不改变后继登记及其 TTL。
     *
     * @param tenant 已验证的租户标识
     * @param flow 固定流程 UUID
     * @param owner 本次登记返回的随机持有者标识
     * @param result 数据库已确认的结果或释放指令
     * @param retryMillis 重试冷却时间，1 至 3600 秒，以毫秒计
     * @return 成功转换本次登记时返回 true；登记过期或已换持有者时返回 false
     */
    public boolean record(String tenant, String flow, String owner, Result result, long retryMillis) {
        if (owner == null || !owner.matches("[a-f0-9-]{36}") || result == null
                || retryMillis < 1_000L || retryMillis > 3_600_000L) {
            throw new IllegalArgumentException("invalid revocation registration result");
        }
        Long recorded = redisOps.getStringRedisTemplate().execute(RECORD,
                Collections.singletonList(key(tenant, flow)), "PROCESSING:" + owner, result.name(),
                Long.toString(result == Result.RETRY ? retryMillis : TERMINAL_TTL_MILLIS));
        if (recorded == null) {
            throw new IllegalStateException("unknown revocation registration result");
        }
        return Long.valueOf(1).equals(recorded);
    }

    private static String key(String tenant, String flow) {
        if (tenant == null || !tenant.matches("[A-Za-z0-9_-]{1,64}") || flow == null
                || !flow.matches("[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}")) {
            throw new IllegalArgumentException("invalid revocation registration key");
        }
        // Lua 只访问单键，天然兼容 Redis Cluster 的同槽要求。
        return PREFIX + "{" + tenant + ":" + flow + "}";
    }
}
