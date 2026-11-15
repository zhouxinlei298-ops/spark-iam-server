package com.github.sparkzxl.oauth.administration.principal.infrastructure.cache;

import com.github.sparkzxl.cache.redis.RedisOps;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import com.github.sparkzxl.oauth.sharedkernel.oauth.OauthConstant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * <p>
 * Redis 邮箱变更验证码存储测试
 * </p>
 * <p>锁定短 TTL、发送限流、失败次数上限以及不落明文目标/验证码的键值设计。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-22
 */
@ExtendWith(MockitoExtension.class)
class RedisSelfContactEmailCodeStoreTest {

    private static final String BINDING = "tenant-a|42|new.person@example.test";
    private static final String SEND_QUOTA_BINDING = "tenant-a|42";
    private static final String PREFIX =
            OauthConstant.AUTHORIZATION_CACHE_PREFIX + "self-contact-email:";
    private static final String USER_SCOPE =
            PREFIX + "{" + sha256(SEND_QUOTA_BINDING) + "}";

    @Mock
    private RedisOps redisOps;
    @Mock
    private StringRedisTemplate redisTemplate;

    private RedisSelfContactEmailCodeStore store;

    @BeforeEach
    void setUp() {
        store = new RedisSelfContactEmailCodeStore(redisOps);
    }

    @Test
    void sendQuotaUsesAtomicFixedWindowAndHashedKey() {
        when(redisOps.getStringRedisTemplate()).thenReturn(redisTemplate);
        AtomicReference<Object[]> arguments = new AtomicReference<>();
        when(redisTemplate.execute(anyScript(), anyKeys(), anyArgs())).thenAnswer(invocation -> {
            arguments.set(invocation.getArguments());
            return 1L;
        });

        assertThat(store.tryAcquireSendQuota("tenant-a", 42L, "new.person@example.test")).isTrue();

        DefaultRedisScript<?> script = (DefaultRedisScript<?>) arguments.get()[0];
        @SuppressWarnings("unchecked")
        List<String> keys = (List<String>) arguments.get()[1];
        Object[] args = java.util.Arrays.copyOfRange(arguments.get(), 2, arguments.get().length);
        assertThat(script.getScriptAsString())
                .contains("redis.call('INCR', KEYS[1])")
                .contains("redis.call('PEXPIRE', KEYS[1], tonumber(ARGV[1]))")
                .contains("count > tonumber(ARGV[2])");
        assertThat(keys).containsExactly(USER_SCOPE + ":send-quota");
        assertThat(args).containsExactly("600000", "3");
    }

    @Test
    void issueStoresOnlyTheHashedBoundCodeWithAShortTtl() {
        when(redisOps.getStringRedisTemplate()).thenReturn(redisTemplate);
        AtomicReference<Object[]> arguments = new AtomicReference<>();
        when(redisTemplate.execute(anyScript(), anyKeys(), anyArgs())).thenAnswer(invocation -> {
            arguments.set(invocation.getArguments());
            return 1L;
        });

        assertThat(store.issue("tenant-a", 42L, "new.person@example.test", "123456")).isTrue();

        DefaultRedisScript<?> script = (DefaultRedisScript<?>) arguments.get()[0];
        @SuppressWarnings("unchecked")
        List<String> keys = (List<String>) arguments.get()[1];
        Object[] args = java.util.Arrays.copyOfRange(arguments.get(), 2, arguments.get().length);
        assertThat(script.getScriptAsString())
                .contains("redis.call('SET', KEYS[1], ARGV[1], 'PX', tonumber(ARGV[2]))")
                .contains("redis.call('DEL', KEYS[2])");
        assertThat(keys).containsExactly(
                USER_SCOPE + ":code:" + sha256(BINDING),
                USER_SCOPE + ":attempts:" + sha256(BINDING));
        assertThat(args).containsExactly(sha256(BINDING + "|123456"), "300000");
    }

    @Test
    void verifyAtomicallyCapsFailuresAndConsumesSuccess() {
        when(redisOps.getStringRedisTemplate()).thenReturn(redisTemplate);
        AtomicReference<Object[]> arguments = new AtomicReference<>();
        when(redisTemplate.execute(anyScript(), anyKeys(), anyArgs())).thenAnswer(invocation -> {
            arguments.set(invocation.getArguments());
            return 1L;
        });

        assertThat(store.verify("tenant-a", 42L, "new.person@example.test", "123456")).isTrue();

        DefaultRedisScript<?> script = (DefaultRedisScript<?>) arguments.get()[0];
        @SuppressWarnings("unchecked")
        List<String> keys = (List<String>) arguments.get()[1];
        Object[] args = java.util.Arrays.copyOfRange(arguments.get(), 2, arguments.get().length);
        assertThat(script.getScriptAsString())
                .contains("local attempts = redis.call('INCR', KEYS[2])")
                .contains("attempts >= tonumber(ARGV[3])")
                .contains("redis.call('DEL', KEYS[1], KEYS[2], KEYS[3])");
        assertThat(keys).containsExactly(
                USER_SCOPE + ":code:" + sha256(BINDING),
                USER_SCOPE + ":attempts:" + sha256(BINDING),
                USER_SCOPE + ":send-quota");
        assertThat(args).containsExactly(sha256(BINDING + "|123456"), "600000", "5");
        verify(redisTemplate).execute(anyScript(), anyKeys(), anyArgs());
    }

    private static DefaultRedisScript<Long> anyScript() {
        return any();
    }

    private static List<String> anyKeys() {
        return any();
    }

    private static Object[] anyArgs() {
        return any();
    }

    private static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder(digest.length * 2);
            for (byte item : digest) {
                result.append(String.format("%02x", item));
            }
            return result.toString();
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }
}
