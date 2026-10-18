package org.apollo.oauth.administration.principal.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.cache.redis.RedisOps;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;
import org.apollo.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 公共注册与密码重置状态存储
 * </p>
 * <p>
 * 使用 Redis 保存短生命周期状态与验证码摘要，并绑定租户和账号标识，保证验证码只能被消费一次。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-26 22:20:00
 */
@Service
public class PublicRegistrationStateStore {
    private static final String PREFIX = CacheKeyDefinition.AUTHORIZATION_CACHE_PREFIX + "public-registration:";
    private static final Duration TTL = Duration.ofMinutes(10);
    private static final int MAX_VERIFICATION_ATTEMPTS = 5;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final DefaultRedisScript<String> CONSUME_VERIFIED = consumeScript();
    private static final DefaultRedisScript<Long> ISSUE_CODE = issueCodeScript();

    private final RedisOps redisOps;
    private final ObjectMapper objectMapper;

    /**
     * 创建公共注册状态存储
     *
     * @param redisOps     Redis 操作组件
     * @param objectMapper JSON 序列化器
     */
    public PublicRegistrationStateStore(RedisOps redisOps, ObjectMapper objectMapper) {
        this.redisOps = redisOps;
        this.objectMapper = objectMapper;
    }

    /**
     * 创建未绑定账号标识的流程状态
     *
     * @param tenant  租户 ID
     * @param method  验证方式
     * @param purpose 流用途
     * @return 状态 ID
     */
    public String create(String tenant, String method, String purpose) {
        return create(tenant, method, purpose, null);
    }

    /**
     * 创建已绑定账号标识摘要的流程状态
     *
     * @param tenant     租户 ID
     * @param method     验证方式
     * @param purpose    流用途
     * @param identifier 账号标识
     * @return 状态 ID
     */
    public String create(String tenant, String method, String purpose, String identifier) {
        String id = UUID.randomUUID().toString();
        put(id, new State(tenant, method, purpose, identifier == null ? null : hash(identifier),
                System.currentTimeMillis() + TTL.toMillis()));
        return id;
    }

    /**
     * 为指定账号标识签发验证码
     *
     * @param id         状态 ID
     * @param tenant     租户 ID
     * @param identifier 账号标识
     * @return 签发成功时返回验证码
     */
    public Optional<String> issueCode(String id, String tenant, String identifier) {
        String currentStateJson = raw(id);
        if (currentStateJson == null) {
            return Optional.empty();
        }
        State state;
        try {
            state = objectMapper.readValue(currentStateJson, State.class);
        } catch (Exception exception) {
            return Optional.empty();
        }
        if (!tenant.equals(state.tenant) || state.expired()) {
            return Optional.empty();
        }
        String identifierHash = hash(identifier);
        if (state.identifierHash != null && !state.identifierHash.equals(identifierHash)) {
            return Optional.empty();
        }
        state.identifierHash = identifierHash;
        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        try {
            Long issued = redisOps.getStringRedisTemplate().execute(ISSUE_CODE,
                    Arrays.asList(key(id), codeKey(id), attemptKey(id)),
                    currentStateJson,
                    verificationValue(tenant, identifierHash, code),
                    String.valueOf(TTL.toMillis()),
                    objectMapper.writeValueAsString(state));
            return Long.valueOf(1L).equals(issued) ? Optional.of(code) : Optional.empty();
        } catch (Exception exception) {
            return Optional.empty();
        }
    }

    /**
     * 原子校验并一次性消费验证码状态
     *
     * @param id         状态 ID
     * @param tenant     租户 ID
     * @param identifier 账号标识
     * @param code       验证码
     * @return 校验通过时返回流程状态
     */
    public Optional<State> consumeVerified(String id, String tenant, String identifier, String code) {
        if (blank(id) || blank(tenant) || blank(identifier) || blank(code)) {
            return Optional.empty();
        }
        String stateJson = redisOps.getStringRedisTemplate().execute(CONSUME_VERIFIED,
                Arrays.asList(key(id), codeKey(id), attemptKey(id)),
                verificationValue(tenant, hash(identifier), code), String.valueOf(MAX_VERIFICATION_ATTEMPTS));
        if (stateJson == null) {
            return Optional.empty();
        }
        try {
            State state = objectMapper.readValue(stateJson, State.class);
            if (state.expired() || !tenant.equals(state.tenant) || !hash(identifier).equals(state.identifierHash)) {
                return Optional.empty();
            }
            return Optional.of(state);
        } catch (Exception ignored) {
            return Optional.empty();
        }
    }

    /**
     * 作废指定流程状态与验证码
     *
     * @param id 状态 ID
     */
    public void invalidate(String id) {
        redisOps.del(key(id), codeKey(id), attemptKey(id));
    }

    /**
     * 读取流程状态
     *
     * @param id 状态 ID
     * @return 流程状态
     */
    private Optional<State> get(String id) {
        String value = raw(id);
        if (value == null) {
            return Optional.empty();
        }
        try {
            return value == null ? Optional.empty() : Optional.of(objectMapper.readValue(value, State.class));
        } catch (Exception ignored) {
            return Optional.empty();
        }
    }

    /**
     * 读取流程状态原始 JSON
     *
     * @param id 状态 ID
     * @return 原始 JSON；不存在或 Redis 异常时返回 {@code null}
     */
    private String raw(String id) {
        try {
            return redisOps.getStringRedisTemplate().opsForValue().get(key(id));
        } catch (Exception ignored) {
            return null;
        }
    }

    /**
     * 保存流程状态
     *
     * @param id    状态 ID
     * @param state 流程状态
     */
    private void put(String id, State state) {
        try {
            redisOps.getStringRedisTemplate().opsForValue().set(key(id), objectMapper.writeValueAsString(state), TTL);
        } catch (Exception exception) {
            throw new IllegalStateException("registration state unavailable", exception);
        }
    }

    /**
     * 构造验证码存储摘要
     *
     * @param tenant         租户 ID
     * @param identifierHash 账号标识摘要
     * @param code           验证码
     * @return 验证码摘要
     */
    private String verificationValue(String tenant, String identifierHash, String code) {
        return hash(tenant + ":" + identifierHash + ":" + code);
    }

    /**
     * 计算 SHA-256 摘要
     *
     * @param value 原始值
     * @return 十六进制摘要
     */
    private static String hash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.trim().getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                result.append(String.format("%02x", b));
            }
            return result.toString();
        } catch (Exception exception) {
            throw new IllegalStateException("SHA-256 unavailable", exception);
        }
    }

    /**
     * 创建原子消费验证码的 Redis 脚本
     *
     * @return Redis 脚本
     */
    private static DefaultRedisScript<String> consumeScript() {
        DefaultRedisScript<String> script = new DefaultRedisScript<>();
        script.setResultType(String.class);
        script.setScriptText("local state = redis.call('GET', KEYS[1]); "
                + "local expected = redis.call('GET', KEYS[2]); "
                + "if not state or not expected then return nil; end; "
                + "if expected ~= ARGV[1] then local attempts = redis.call('INCR', KEYS[3]); "
                + "if attempts == 1 then redis.call('EXPIRE', KEYS[3], 600); end; "
                + "if attempts >= tonumber(ARGV[2]) then redis.call('DEL', KEYS[1], KEYS[2], KEYS[3]); end; return nil; end; "
                + "redis.call('DEL', KEYS[1], KEYS[2], KEYS[3]); return state;");
        return script;
    }

    /**
     * 创建原子签发验证码的 Redis 脚本
     *
     * @return Redis 脚本
     */
    private static DefaultRedisScript<Long> issueCodeScript() {
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setResultType(Long.class);
        script.setScriptText("local state = redis.call('GET', KEYS[1]); "
                + "if not state or state ~= ARGV[1] then return 0; end; "
                + "redis.call('SET', KEYS[1], ARGV[4], 'PX', tonumber(ARGV[3])); "
                + "redis.call('SET', KEYS[2], ARGV[2], 'PX', tonumber(ARGV[3])); "
                + "redis.call('DEL', KEYS[3]); return 1;");
        return script;
    }

    /**
     * 判断值是否为空白
     *
     * @param value 输入值
     * @return 为空白时返回 {@code true}
     */
    private static boolean blank(String value) {
        return value == null || value.trim().isEmpty();
    }

    /**
     * 构造状态键
     *
     * @param id 状态 ID
     * @return 状态键
     */
    private String key(String id) {
        return PREFIX + id;
    }

    /**
     * 构造验证码键
     *
     * @param id 状态 ID
     * @return 验证码键
     */
    private String codeKey(String id) {
        return key(id) + ":code";
    }

    /**
     * 构造尝试次数键
     *
     * @param id 状态 ID
     * @return 尝试次数键
     */
    private String attemptKey(String id) {
        return key(id) + ":attempts";
    }

    /**
     * <p>
     * 公共账号流程状态
     * </p>
     *
     * @author zhouxinlei
     * @version 1.0
     * @since 2026-08-26 22:20:00
     */
    public static class State {
        public String tenant;
        public String method;
        public String purpose;
        public String identifierHash;
        public long expiresAt;

        /**
         * 创建反序列化用流程状态
         */
        public State() {
        }

        /**
         * 创建流程状态
         *
         * @param tenant         租户 ID
         * @param method         验证方式
         * @param purpose        流程用途
         * @param identifierHash 账号标识摘要
         * @param expiresAt      过期时间戳
         */
        State(String tenant, String method, String purpose, String identifierHash, long expiresAt) {
            this.tenant = tenant;
            this.method = method;
            this.purpose = purpose;
            this.identifierHash = identifierHash;
            this.expiresAt = expiresAt;
        }

        /**
         * 判断流程状态是否过期
         *
         * @return 已过期时返回 {@code true}
         */
        boolean expired() {
            return System.currentTimeMillis() > expiresAt;
        }
    }
}
