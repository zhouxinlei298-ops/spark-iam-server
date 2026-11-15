package com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import com.github.sparkzxl.oauth.sharedkernel.oauth.OauthConstant;
import com.github.sparkzxl.oauth.iam.authorization.application.sensitive.SensitiveOperationChallenge;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.redis.connection.RedisClusterConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * 敏感操作挑战存储真实 Redis Cluster 集成测试（0013 方案 §13 / M1.5，Cluster 审计 P2 修复验收）。
 *
 * <p>修复前：SAVE 3 键跨槽且含 {@code ARGV[4] .. old} 拼键（代理静态拒绝）、CONSUME/
 * FAILED_ATTEMPT 各 4 键跨槽——生产（集群 Proxy）凡过前置检查的挑战保存即 CROSSSLOT。
 * 修复后：挑战族（挑战/尝试/活跃索引）统一 {@code {tenant:subject}} hash tag 同槽、
 * SAVE 两段式 CAS（Java 先读活跃索引，旧键显式 KEYS）、主体索引集维护移 Java。
 * 本测试显式连接真实单节点集群（redis-cluster-verify 容器，8.6.1），覆盖 SAVE 作旧、
 * CONSUME、FAILED_ATTEMPT、markKnowledgeVerified 四脚本与并发双建竞态。</p>
 *
 * <p>显式开启（{@code SPARK_SENSITIVE_OPERATION_REDIS_CLUSTER_E2E=true}）；目标集群与
 * 密码可用环境变量覆盖（{@code SPARK_E2E_REDIS_CLUSTER_HOST:PORT}/
 * {@code SPARK_E2E_REDIS_CLUSTER_PASSWORD}）；无集群环境时跳过并注明。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-14
 */
@EnabledIfEnvironmentVariable(named = "SPARK_SENSITIVE_OPERATION_REDIS_CLUSTER_E2E", matches = "true",
        disabledReason = "未提供真实 Redis Cluster（设置 SPARK_SENSITIVE_OPERATION_REDIS_CLUSTER_E2E=true "
                + "并启动 redis-cluster-verify 容器后运行）")
class RedisSensitiveOperationChallengeStoreClusterE2ETest {

    private static final String HOST = System.getenv().getOrDefault("SPARK_E2E_REDIS_CLUSTER_HOST", "127.0.0.1");
    private static final int PORT = Integer.parseInt(
            System.getenv().getOrDefault("SPARK_E2E_REDIS_CLUSTER_PORT", "6390"));
    private static final String PASSWORD = System.getenv().getOrDefault(
            "SPARK_E2E_REDIS_CLUSTER_PASSWORD", "123456");

    private static final String PREFIX = OauthConstant.AUTHORIZATION_CACHE_PREFIX + "sensitive-op:";
    private static final String TENANT = "master";
    private static final String SUBJECT = "e2e-cluster-subject";
    private static final String OPERATION_TYPE = "SQL_WORK_ORDER_EXECUTE";
    private static final String REFERENCE = "WO-E2E-CLUSTER";
    private static final long TTL_MILLIS = Duration.ofMinutes(3).toMillis();

    private static LettuceConnectionFactory connectionFactory;
    private static StringRedisTemplate redisTemplate;
    private static RedisSensitiveOperationChallengeStore store;

    @BeforeAll
    static void connect() {
        RedisClusterConfiguration configuration = new RedisClusterConfiguration(
                Collections.singletonList(HOST + ":" + PORT));
        configuration.setPassword(PASSWORD);
        connectionFactory = new LettuceConnectionFactory(configuration);
        connectionFactory.afterPropertiesSet();
        redisTemplate = new StringRedisTemplate(connectionFactory);
        redisTemplate.afterPropertiesSet();
        store = new RedisSensitiveOperationChallengeStore(redisTemplate, new ObjectMapper());
        cleanup();
    }

    @AfterAll
    static void close() {
        if (connectionFactory != null) {
            connectionFactory.destroy();
        }
    }

    @AfterEach
    void cleanSubject() {
        cleanup();
    }

    private static void cleanup() {
        Set<String> keys = redisTemplate.keys(PREFIX + "*e2e-cluster*");
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
        }
        redisTemplate.delete(PREFIX + "subject-challenges:" + SUBJECT);
    }

    private static SensitiveOperationChallenge challenge(String challengeId) {
        Instant now = Instant.now();
        return new SensitiveOperationChallenge(challengeId, TENANT, SUBJECT, OPERATION_TYPE,
                REFERENCE, Collections.emptyMap(), "hash-" + challengeId,
                new LinkedHashSet<>(Arrays.asList("TOTP", "WEBAUTHN")), "TOTP", "摘要",
                now, now.plusMillis(TTL_MILLIS));
    }

    private static String challengeKey(String challengeId) {
        return PREFIX + "challenge:{" + TENANT + ":" + SUBJECT + "}:" + challengeId;
    }

    /** 镜像 store 的 SHA-256 十六进制摘要（活跃索引引用段），保证键名一致。 */
    private static String digest(String value) {
        try {
            byte[] hash = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte item : hash) {
                hex.append(String.format("%02x", item));
            }
            return hex.toString();
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }

    private static String activeIndexKey() {
        return PREFIX + "active:{" + TENANT + ":" + SUBJECT + "}:" + OPERATION_TYPE + ":"
                + digest(REFERENCE);
    }

    /**
     * 槽一致性：挑战、尝试、活跃索引三键必须同槽（hash tag 生效），
     * 主体索引集与挑战键必须异槽（跨租户语义，不在 tag 内）。
     */
    @Test
    void challengeFamilyKeysShareSlotViaHashTag() {
        String challengeId = "e2e-cluster-slot";
        store.save(challenge(challengeId));
        Long challengeSlot = keySlot(challengeKey(challengeId));
        Long attemptsSlot = keySlot(challengeKey(challengeId) + ":attempts");
        Long activeSlot = keySlot(activeIndexKey());
        Long subjectSlot = keySlot(PREFIX + "subject-challenges:" + SUBJECT);
        assertEquals(challengeSlot, attemptsSlot, "挑战键与尝试键必须同槽");
        assertEquals(challengeSlot, activeSlot, "挑战键与活跃索引键必须同槽");
        assertNotEquals(challengeSlot, subjectSlot, "主体索引集不应进入 hash tag");
    }

    /**
     * SAVE 作旧：同引用第二次保存后，旧挑战键与旧尝试键被原子删除，活跃索引指向新挑战。
     */
    @Test
    void saveSupersedesActiveChallengeAtomicallyOnCluster() {
        store.save(challenge("e2e-cluster-old"));
        store.save(challenge("e2e-cluster-new"));

        assertFalse(redisTemplate.hasKey(challengeKey("e2e-cluster-old")), "旧挑战键必须被作旧删除");
        assertFalse(redisTemplate.hasKey(challengeKey("e2e-cluster-old") + ":attempts"),
                "旧尝试键必须被作旧删除");
        assertEquals("e2e-cluster-new", redisTemplate.opsForValue().get(activeIndexKey()),
                "活跃索引必须指向新挑战");
        assertTrue(store.find(TENANT, SUBJECT, "e2e-cluster-new").isPresent());
        assertFalse(store.find(TENANT, SUBJECT, "e2e-cluster-old").isPresent());
    }

    /**
     * 并发双建竞态（§13.1）：活跃索引被并发改写后 CAS 未命中——不删旧键、照常落新，
     * 孤儿旧键由 TTL 兜底（此处以手工改写索引模拟并发窗口）。
     */
    @Test
    void concurrentDoubleSaveKeepsNewChallengeAndOrphansOldOnCasMiss() {
        store.save(challenge("e2e-cluster-race-old"));
        // 模拟并发窗口：另一实例刚改写活跃索引。
        redisTemplate.opsForValue().set(activeIndexKey(), "e2e-cluster-race-stolen",
                Duration.ofMillis(TTL_MILLIS));
        store.save(challenge("e2e-cluster-race-new"));

        assertEquals("e2e-cluster-race-new", redisTemplate.opsForValue().get(activeIndexKey()));
        assertTrue(redisTemplate.hasKey(challengeKey("e2e-cluster-race-old")),
                "CAS 未命中时不得删除旧挑战键");
        assertTrue(store.find(TENANT, SUBJECT, "e2e-cluster-race-new").isPresent());
    }

    /**
     * CONSUME 即焚：挑战、尝试、活跃索引同槽原子删除，主体索引集成员由 Java 侧 SREM。
     */
    @Test
    void consumeRemovesChallengeFamilyAndSubjectIndexMemberOnCluster() {
        store.save(challenge("e2e-cluster-consume"));
        assertTrue(Boolean.TRUE.equals(
                redisTemplate.opsForSet().isMember(PREFIX + "subject-challenges:" + SUBJECT,
                        challengeKey("e2e-cluster-consume"))), "保存后主体索引集必须收录挑战键");

        Optional<SensitiveOperationChallenge> consumed =
                store.consume(TENANT, SUBJECT, "e2e-cluster-consume");
        assertTrue(consumed.isPresent());
        assertFalse(redisTemplate.hasKey(challengeKey("e2e-cluster-consume")));
        assertFalse(redisTemplate.hasKey(activeIndexKey()));
        assertFalse(Boolean.TRUE.equals(
                redisTemplate.opsForSet().isMember(PREFIX + "subject-challenges:" + SUBJECT,
                        challengeKey("e2e-cluster-consume"))), "消费后索引成员必须被清理");
    }

    /**
     * FAILED_ATTEMPT：计次达上限焚挑战+活跃索引，索引成员由 Java 侧 SREM；未达上限不动。
     */
    @Test
    void failedAttemptsBurnChallengeAndCleanSubjectIndexOnCluster() {
        store.save(challenge("e2e-cluster-attempt"));
        assertEquals(1, store.recordFailedAttempt(TENANT, SUBJECT, "e2e-cluster-attempt", 5));
        assertTrue(store.find(TENANT, SUBJECT, "e2e-cluster-attempt").isPresent(),
                "未达上限时挑战必须保留");
        for (int attempt = 2; attempt <= 5; attempt++) {
            assertEquals(attempt, store.recordFailedAttempt(TENANT, SUBJECT, "e2e-cluster-attempt", 5));
        }
        assertFalse(store.find(TENANT, SUBJECT, "e2e-cluster-attempt").isPresent(),
                "达上限后挑战必须被焚毁");
        assertFalse(Boolean.TRUE.equals(redisTemplate.opsForSet().isMember(
                PREFIX + "subject-challenges:" + SUBJECT, challengeKey("e2e-cluster-attempt"))));
    }

    /**
     * markKnowledgeVerified 单键 CAS：匹配写回且剩余 TTL 保留；不匹配（挑战已焚）返回 false。
     */
    @Test
    void markKnowledgeVerifiedCasRewritesWithRemainingTtlOnCluster() {
        SensitiveOperationChallenge challenge = challenge("e2e-cluster-knowledge");
        store.save(challenge);
        Long before = redisTemplate.getExpire(challengeKey("e2e-cluster-knowledge"),
                java.util.concurrent.TimeUnit.MILLISECONDS);
        assertTrue(before != null && before > 0);

        assertTrue(store.markKnowledgeVerified(TENANT, SUBJECT, "e2e-cluster-knowledge",
                challenge, Instant.now()));
        Optional<SensitiveOperationChallenge> marked =
                store.find(TENANT, SUBJECT, "e2e-cluster-knowledge");
        assertTrue(marked.isPresent() && marked.get().getKnowledgeVerifiedAt() != null);
        Long after = redisTemplate.getExpire(challengeKey("e2e-cluster-knowledge"),
                java.util.concurrent.TimeUnit.MILLISECONDS);
        assertTrue(after != null && after > 0 && after <= before, "剩余 TTL 必须保留而非重置");

        // 挑战焚毁后 CAS 未命中：返回 false，不写任何键。
        store.consume(TENANT, SUBJECT, "e2e-cluster-knowledge");
        assertFalse(store.markKnowledgeVerified(TENANT, SUBJECT, "e2e-cluster-knowledge",
                marked.get(), Instant.now()));
        assertNull(redisTemplate.opsForValue().get(challengeKey("e2e-cluster-knowledge")));
    }

    /**
     * Redis Cluster 槽位计算：CRC16(XMODEM) mod 16384（与 CLUSTER KEYSLOT 同源算法）。
     * 仅测试内用于断言 hash tag 语义，不参与生产键名。
     */
    private static long keySlot(String key) {
        // Redis hash tag 规则：键含 '{...}' 时仅对首个标签内容取槽。
        int open = key.indexOf('{');
        int close = key.indexOf('}', open >= 0 ? open : 0);
        if (open >= 0 && close > open + 1) {
            key = key.substring(open + 1, close);
        }
        int crc = 0;
        for (byte item : key.getBytes(java.nio.charset.StandardCharsets.UTF_8)) {
            crc = crc ^ ((item & 0xFF) << 8);
            for (int bit = 0; bit < 8; bit++) {
                if ((crc & 0x8000) != 0) {
                    crc = ((crc << 1) ^ 0x1021) & 0xFFFF;
                } else {
                    crc = (crc << 1) & 0xFFFF;
                }
            }
        }
        return crc & 0x3FFF;
    }
}
