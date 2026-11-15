package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.security.keyring.api.VerificationSecretCipher;
import com.github.sparkzxl.cache.redis.RedisOps;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import com.github.sparkzxl.oauth.sharedkernel.oauth.OauthConstant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * <p>
 * 公共注册与密码重置状态存储测试
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-27 09:55:00
 */
@ExtendWith(MockitoExtension.class)
class PublicRegistrationStateStoreTest {

    private static final String PREFIX =
            OauthConstant.AUTHORIZATION_CACHE_PREFIX + "public-registration:";

    @Mock
    private RedisOps redisOps;
    @Mock
    private StringRedisTemplate redisTemplate;
    @Mock
    private ValueOperations<String, String> valueOperations;

    @Mock
    private VerificationSecretCipher secretCipher;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private PublicRegistrationStateStore store;

    /**
     * 构建状态存储。
     */
    @BeforeEach
    void setUp() {
        store = new PublicRegistrationStateStore(redisOps, objectMapper, secretCipher);
    }

    /**
     * 验证验证码签发使用 Redis Lua 按原始状态 JSON 原子比较并写入。
     */
    @Test
    void issueCodeUsesAtomicCompareAndSetWithRawAndUpdatedStateJson() throws Exception {
        String tenant = "tenant-a";
        String identifier = "user@example.test";
        PublicRegistrationStateStore.State state = new PublicRegistrationStateStore.State(tenant,
                "email", "registration", null, System.currentTimeMillis() + 600_000L);
        String currentJson = objectMapper.writeValueAsString(state);
        when(redisOps.getStringRedisTemplate()).thenReturn(redisTemplate);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(PREFIX + "{reg-1}")).thenReturn(currentJson);
        when(secretCipher.encrypt(org.mockito.ArgumentMatchers.anyString())).thenReturn("encrypted-code");
        AtomicReference<Object[]> arguments = new AtomicReference<>();
        when(redisTemplate.execute(anyScript(), anyKeys(), anyArgs())).thenAnswer(invocation -> {
            arguments.set(invocation.getArguments());
            return 1L;
        });

        Optional<String> code = store.issueCode("reg-1", tenant, identifier, "registration", "email");

        assertThat(code).isNotEmpty();
        verify(redisTemplate).execute(anyScript(), anyKeys(), anyArgs());
        Object[] invocationArguments = arguments.get();
        DefaultRedisScript<?> script = (DefaultRedisScript<?>) invocationArguments[0];
        @SuppressWarnings("unchecked")
        List<String> keys = (List<String>) invocationArguments[1];
        Object[] args = java.util.Arrays.copyOfRange(invocationArguments, 2, invocationArguments.length);
        assertThat(script.getScriptAsString())
                .contains("state ~= ARGV[1]")
                .contains("redis.call('SET', KEYS[1], ARGV[3], 'PX', ttl)");
        assertThat(keys).containsExactly(
                PREFIX + "{reg-1}",
                PREFIX + "{reg-1}:code",
                PREFIX + "{reg-1}:attempts");
        state.identifierHash = sha256(identifier);
        assertThat(args[0]).isEqualTo(currentJson);
        assertThat(args[1]).isEqualTo("encrypted-code");
        org.mockito.ArgumentCaptor<String> protectedValue = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(secretCipher).encrypt(protectedValue.capture());
        String expected = objectMapper.writeValueAsString(java.util.Arrays.asList(
                "public-account-code-v2", "reg-1", tenant, "registration", "email", sha256(identifier),
                null, null, null, code.get()));
        // 断言失败时也不得由测试框架输出含验证码的明文。
        assertThat(expected.equals(protectedValue.getValue())).isTrue();
        PublicRegistrationStateStore.State updated = objectMapper.readValue((String) args[2],
                PublicRegistrationStateStore.State.class);
        assertThat(updated.tenant).isEqualTo(state.tenant);
        assertThat(updated.identifierHash).isEqualTo(state.identifierHash);
        assertThat(updated.expiresAt).isEqualTo(state.expiresAt);
        assertThat(updated.sendCount).isEqualTo(1);
        assertThat(updated.nextSendAt).isGreaterThan(System.currentTimeMillis());
    }

    /** 错误用途在解密和脚本执行之前拒绝，不能消耗正确流程的验证码预算。 */
    @Test
    void wrongPurposeDoesNotReadCodeOrRunScript() throws Exception {
        PublicRegistrationStateStore.State state = new PublicRegistrationStateStore.State("tenant-a",
                "email", "registration", sha256("user@example.test"), System.currentTimeMillis() + 60_000L);
        when(redisOps.getStringRedisTemplate()).thenReturn(redisTemplate);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(PREFIX + "{reg-1}")).thenReturn(objectMapper.writeValueAsString(state));

        assertThat(store.consumeVerified("reg-1", "tenant-a", "user@example.test", "test-code",
                "password-reset", "email").isPresent()).isFalse();

        org.mockito.Mockito.verifyNoInteractions(secretCipher);
        verify(redisTemplate, org.mockito.Mockito.never()).execute(anyScript(), anyKeys(), anyArgs());
    }

    /** 密钥撤销、密文篡改或加密服务故障都不能退回裸摘要或执行消费脚本。 */
    @Test
    void cipherFailureRejectsWithoutConsumption() throws Exception {
        PublicRegistrationStateStore.State state = new PublicRegistrationStateStore.State("tenant-a",
                "email", "registration", sha256("user@example.test"), System.currentTimeMillis() + 60_000L);
        when(redisOps.getStringRedisTemplate()).thenReturn(redisTemplate);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(PREFIX + "{reg-1}")).thenReturn(objectMapper.writeValueAsString(state));
        when(valueOperations.get(PREFIX + "{reg-1}:code")).thenReturn("unavailable-envelope");
        when(secretCipher.decrypt("unavailable-envelope")).thenThrow(new IllegalStateException("cipher unavailable"));

        assertThat(store.consumeVerified("reg-1", "tenant-a", "user@example.test", "test-code",
                "registration", "email").isPresent()).isFalse();

        verify(redisTemplate, org.mockito.Mockito.never()).execute(anyScript(), anyKeys(), anyArgs());
    }

    /** Redis 不可用时保守拒绝，不能使用本地替代状态放行。 */
    @Test
    void redisFailureRejectsWithoutFallback() {
        when(redisOps.getStringRedisTemplate()).thenThrow(new IllegalStateException("redis unavailable"));
        assertThat(store.consumeVerified("reg-1", "tenant-a", "user@example.test", "test-code",
                "registration", "email").isPresent()).isFalse();
        org.mockito.Mockito.verifyNoInteractions(secretCipher);
    }

    /**
     * 匹配任意 Redis 脚本。
     *
     * @return 脚本匹配器
     */
    private static DefaultRedisScript<Long> anyScript() {
        return org.mockito.ArgumentMatchers.any();
    }

    /**
     * 匹配任意 Redis 键集合。
     *
     * @return 键集合匹配器
     */
    private static List<String> anyKeys() {
        return org.mockito.ArgumentMatchers.any();
    }

    /**
     * 匹配任意 Redis 参数。
     *
     * @return 参数匹配器
     */
    private static Object[] anyArgs() {
        return org.mockito.ArgumentMatchers.any();
    }

    /**
     * 计算 SHA-256 摘要。
     *
     * @param value 原始值
     * @return 十六进制摘要
     */
    private static String sha256(String value) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(value.trim().getBytes(StandardCharsets.UTF_8));
        StringBuilder result = new StringBuilder(digest.length * 2);
        for (byte item : digest) {
            result.append(String.format("%02x", item));
        }
        return result.toString();
    }
}
