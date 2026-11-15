package com.github.sparkzxl.oauth.iam.authorization.infrastructure.flow;

import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.flow.FlowSession;
import com.github.sparkzxl.iam.flow.FlowSource;
import com.github.sparkzxl.iam.flow.engine.FlowSessionLease;
import com.github.sparkzxl.iam.flow.engine.FlowSessionLeaseStore;
import com.github.sparkzxl.iam.redis.boot.autoconfigure.IamRedisFlowAutoConfiguration;
import com.github.sparkzxl.iam.redis.boot.autoconfigure.IamRedisProperties;
import com.github.sparkzxl.iam.redis.flow.RedisFlowSessionLeaseStore;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import com.github.sparkzxl.oauth.sharedkernel.oauth.OauthConstant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.serializer.RedisSerializer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Redis流程会话ProductionAssembly测试。
 *
 * @author zhouxinlei
 * @since 2026-08-22
 */
class RedisFlowSessionProductionAssemblyTest {

    private static final String SESSION_KEY = OauthConstant.AUTHORIZATION_CACHE_PREFIX
            + "flow-session:{session-1}:session";
    private static final String LEASE_KEY = OauthConstant.AUTHORIZATION_CACHE_PREFIX
            + "flow-session:{session-1}:lease";
    private static final String FENCE_KEY = OauthConstant.AUTHORIZATION_CACHE_PREFIX
            + "flow-session:{session-1}:fence";

    private RedisTemplate<String, Object> redisTemplate;
    private ValueOperations<String, Object> values;
    private RedisFlowSessionLeaseStore store;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        redisTemplate = mock(RedisTemplate.class);
        values = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(values);
        store = new RedisFlowSessionLeaseStore(redisTemplate, OauthConstant.AUTHORIZATION_CACHE_PREFIX);
    }

    @Test
    void redisStorageModeAssemblesTheUpstreamFlowLeaseStore() {
        assemblyRunner("redis").run(context ->
                assertThat(context).hasSingleBean(FlowSessionLeaseStore.class)
                        .hasSingleBean(RedisFlowSessionLeaseStore.class));
        assemblyRunner("memory").run(context ->
                assertThat(context).doesNotHaveBean(FlowSessionLeaseStore.class));
    }

    @Test
    void claimUsesFencedLuaAndApolloPrefix() {
        FlowSession session = session();
        when(values.get(SESSION_KEY)).thenReturn(session);
        when(redisTemplate.execute(any(DefaultRedisScript.class), any(RedisSerializer.class),
                any(RedisSerializer.class), anyList(),
                any(), any(), any())).thenReturn(7L);

        FlowSessionLease lease = store.claimLease("session-1", "owner-1",
                Instant.now().plusSeconds(30));

        assertThat(lease.session()).isSameAs(session);
        assertThat(lease.owner()).isEqualTo("owner-1");
        assertThat(lease.fencingToken()).isEqualTo(7L);
        ArgumentCaptor<DefaultRedisScript<?>> script =
                ArgumentCaptor.forClass((Class) DefaultRedisScript.class);
        ArgumentCaptor<List<String>> keys = ArgumentCaptor.forClass((Class) List.class);
        verify(redisTemplate).execute(script.capture(), any(RedisSerializer.class),
                any(RedisSerializer.class), keys.capture(), any(), any(), any());
        assertThat(script.getValue().getScriptAsString()).contains("redis.call('INCR',KEYS[3])");
        assertThat(keys.getValue()).containsExactly(SESSION_KEY, LEASE_KEY, FENCE_KEY);
    }

    @Test
    void redisFailuresPropagateInsteadOfFallingBackToMemory() {
        RedisConnectionFailureException failure = new RedisConnectionFailureException("redis unavailable");
        when(values.get(SESSION_KEY)).thenThrow(failure);

        assertThatThrownBy(() -> store.load("session-1")).isSameAs(failure);
    }

    private ApplicationContextRunner assemblyRunner(String storageMode) {
        return new ApplicationContextRunner()
                .withUserConfiguration(IamRedisFlowAutoConfiguration.class)
                .withBean("iamRedisTemplate", RedisTemplate.class, () -> mock(RedisTemplate.class))
                .withBean(RedisConnectionFactory.class, () -> mock(RedisConnectionFactory.class))
                .withBean(IamRedisProperties.class, RedisFlowSessionProductionAssemblyTest::properties)
                .withPropertyValues(
                        "spark-iam.enabled=true",
                        "spark-iam.flow.enabled=true",
                        "spark-iam.flow.session.storage-mode=" + storageMode);
    }

    private static IamRedisProperties properties() {
        IamRedisProperties properties = new IamRedisProperties();
        properties.setKeyPrefix(OauthConstant.AUTHORIZATION_CACHE_PREFIX);
        return properties;
    }

    private static FlowSession session() {
        AuthenticatedIdentity identity = new AuthenticatedIdentity(
                new IdentityPrincipal("user-1", "alice", "Alice", null, "tenant-a",
                        Collections.emptyMap()), Collections.emptySet(),
                Instant.parse("2026-01-01T00:00:00Z"), Collections.emptyMap());
        return new FlowSession("session-1", "browser-v3", "client-a", identity,
                Collections.singletonMap("mfa_challenge_id", "challenge-1"), "csrf-1",
                Instant.now().plusSeconds(300), FlowSource.PLATFORM_DEFAULT, 3,
                "session-hash", "mfa", "interaction-1", "MFA", 1);
    }
}
