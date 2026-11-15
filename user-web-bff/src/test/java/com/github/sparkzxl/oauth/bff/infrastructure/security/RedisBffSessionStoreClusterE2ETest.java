package com.github.sparkzxl.oauth.bff.infrastructure.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.github.sparkzxl.cache.redis.RedisOps;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.Set;
import com.github.sparkzxl.oauth.sharedkernel.oauth.OauthConstant;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.redis.connection.RedisClusterConfiguration;
import org.springframework.data.redis.connection.RedisNode;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * BFF 会话存储真实 Redis Cluster 集成测试（0013 方案 M0.5，Cluster 审计 P1 修复验收）。
 *
 * <p>{@code REMOVE_IF_MATCH} 修复前为「会话键 + 主体索引集」双键脚本且两键无 hash tag，
 * 在 Redis Cluster 上必然 CROSSSLOT 拒绝；修复后为单键 compare-DEL-返回旧值脚本，
 * 主体索引 SREM 由 Java 侧按返回的旧 payload 维护。本测试显式连接真实单节点集群
 * （redis-cluster-verify 容器，8.6.1），覆盖三条路径：命中删除、不匹配保留、索引清理，
 * 并回归触发链「刷新失败 → 会话删 + 索引清 + 不抛异常（非 500）」。</p>
 *
 * <p>显式开启（{@code SPARK_BFF_REDIS_CLUSTER_E2E=true}），目标集群与密码可用环境变量覆盖
 * （{@code SPARK_E2E_REDIS_CLUSTER_HOST:PORT}、{@code SPARK_E2E_REDIS_CLUSTER_PASSWORD}）；
 * 无集群环境时跳过并注明。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-13
 */
@EnabledIfEnvironmentVariable(named = "SPARK_BFF_REDIS_CLUSTER_E2E", matches = "true",
        disabledReason = "未提供真实 Redis Cluster（设置 SPARK_BFF_REDIS_CLUSTER_E2E=true 并启动 redis-cluster-verify 容器后运行）")
class RedisBffSessionStoreClusterE2ETest {

    private static final String HOST = System.getenv().getOrDefault("SPARK_E2E_REDIS_CLUSTER_HOST", "127.0.0.1");
    private static final int PORT = Integer.parseInt(
            System.getenv().getOrDefault("SPARK_E2E_REDIS_CLUSTER_PORT", "6390"));
    private static final String PASSWORD = System.getenv().getOrDefault(
            "SPARK_E2E_REDIS_CLUSTER_PASSWORD", "123456");

    private static final String SESSION_KEY_PREFIX =
            OauthConstant.AUTHORIZATION_CACHE_PREFIX + "bff:session:";
    private static final String SUBJECT_INDEX_PREFIX =
            OauthConstant.AUTHORIZATION_CACHE_PREFIX + "bff:user-sessions:";
    private static final String SESSION_ID = "e2ecluster-session-1";
    private static final String SUBJECT = "e2ecluster-subject";

    private static LettuceConnectionFactory connectionFactory;
    private static StringRedisTemplate redisTemplate;
    private static RedisBffSessionStore store;

    @BeforeAll
    static void connect() {
        RedisClusterConfiguration configuration = new RedisClusterConfiguration(
                Collections.singletonList(HOST + ":" + PORT));
        configuration.setPassword(PASSWORD);
        connectionFactory = new LettuceConnectionFactory(configuration);
        connectionFactory.afterPropertiesSet();
        redisTemplate = new StringRedisTemplate(connectionFactory);
        redisTemplate.afterPropertiesSet();
        RedisOps redisOps = new RedisOps(newClusterObjectTemplate(), redisTemplate, false);
        ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        store = new RedisBffSessionStore(redisOps, objectMapper, null);
        cleanupKeys();
    }

    private static org.springframework.data.redis.core.RedisTemplate<String, Object> newClusterObjectTemplate() {
        org.springframework.data.redis.core.RedisTemplate<String, Object> template =
                new org.springframework.data.redis.core.RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);
        template.afterPropertiesSet();
        return template;
    }

    @AfterAll
    static void close() {
        if (connectionFactory != null) {
            connectionFactory.destroy();
        }
    }

    @AfterEach
    void cleanup() {
        cleanupKeys();
    }

    private static void cleanupKeys() {
        Set<String> keys = redisTemplate.keys(
                OauthConstant.AUTHORIZATION_CACHE_PREFIX + "bff:*" + SESSION_ID + "*");
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
        }
        redisTemplate.delete(SUBJECT_INDEX_PREFIX + SUBJECT);
    }

    /**
     * 命中删除：payload 一致才会删会话键，并按脚本返回的旧 payload 内 subject 清理主体索引
     * （会话键与索引键分属不同槽位，全程不需要跨键脚本）。
     */
    @Test
    void removeSessionIfSameDeletesMatchingSessionAndCleansSubjectIndexOnCluster() {
        BffSession live = saveAndLoadSession(Duration.ofMinutes(5));

        assertTrue(store.removeSessionIfSame(live), "payload 一致时必须返回 removed=true");
        assertNull(redisTemplate.opsForValue().get(SESSION_KEY_PREFIX + SESSION_ID), "会话键必须已删除");
        assertTrue(store.findSessionsBySubject(SUBJECT).isEmpty(), "主体名下必须无活跃会话");
        assertFalse(Boolean.TRUE.equals(redisTemplate.hasKey(SUBJECT_INDEX_PREFIX + SUBJECT)),
                "主体索引空集合必须被顺带清理");
    }

    /**
     * 不匹配保留：存量 payload 与期望不一致（如 token 已轮换）时不删、索引不动，
     * 这正是修复前双键脚本在集群上被 CROSSSLOT 拒绝后「死会话删不掉」的语义底线。
     */
    @Test
    void removeSessionIfSameKeepsSessionWhenStoredPayloadDiffersOnCluster() {
        saveAndLoadSession(Duration.ofMinutes(5));
        BffSession stale = session(Duration.ofMinutes(30));

        assertFalse(store.removeSessionIfSame(stale), "payload 不一致时必须返回 false");
        assertTrue(store.findSession(SESSION_ID).isPresent(), "存量会话必须保留");
        assertEquals(1, store.findSessionsBySubject(SUBJECT).size(), "主体索引必须保留成员");
    }

    /**
     * 触发链回归（Cluster 审计 P1 事发链）：token 刷新失败路径按「findSession → removeSessionIfSame」
     * 调用；修复前 CROSSSLOT 以 IllegalStateException 穿透为 HTTP 500 循环，修复后必须正常删会话、
     * 清索引、不抛异常。
     */
    @Test
    void refreshFailureDiscardChainDeletesSessionAndIndexWithoutErrorOnCluster() {
        saveAndLoadSession(Duration.ofMinutes(5));
        BffSession loaded = store.findSession(SESSION_ID).orElseThrow(() -> new IllegalStateException("session must be found"));

        store.removeSessionIfSame(loaded);

        assertTrue(store.findSessionsBySubject(SUBJECT).isEmpty());
        assertFalse(store.findSession(SESSION_ID).isPresent());
    }

    private BffSession saveAndLoadSession(Duration ttl) {
        store.saveSession(session(ttl));
        return store.findSession(SESSION_ID).orElseThrow(() -> new IllegalStateException("session must be found"));
    }

    private BffSession session(Duration ttl) {
        Instant expiresAt = Instant.now().plus(ttl);
        return new BffSession(SESSION_ID, identity(), "client-1", "csrf", "access", "refresh",
                "Bearer", expiresAt, Collections.emptySet(), expiresAt, null, "handle-e2e",
                Instant.now(), Instant.now(), "203.0.113.7", "ua-e2e");
    }

    private AuthenticatedIdentity identity() {
        return new AuthenticatedIdentity(
                new IdentityPrincipal(SUBJECT, "e2e-cluster", "E2E Cluster", null, "master",
                        Collections.emptyMap()),
                Collections.emptySet(), Instant.now(), Collections.emptyMap());
    }
}
