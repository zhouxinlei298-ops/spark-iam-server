package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.cache.redis.RedisOps;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import com.github.sparkzxl.oauth.keyringtest.KeyringTestSupport;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 公开账号状态的真实 Redis 原子与加密绑定验证；仅连接显式指定的本机隔离实例。
 *
 * <p>不清库，不读取环境凭据，每个测试只清理由自身创建的随机流程键。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-19
 */
@EnabledIfSystemProperty(named = "publicAccount.redisPort", matches = "[0-9]+")
class PublicRegistrationRedisTest {
    private LettuceConnectionFactory connectionFactory;
    private StringRedisTemplate redis;
    private PublicRegistrationStateStore store;
    private final List<String> ids = new ArrayList<>();

    /** 创建使用公开测试材料的真实加密 API 与 Redis 连接，不使用业务环境配置。 */
    @BeforeEach
    void setUp() {
        // Redis DEBUG 会包含命令参数；测试同样禁止将验证码和密文记录到日志。
        ((ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger("io.lettuce.core"))
                .setLevel(ch.qos.logback.classic.Level.WARN);
        ((ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger("org.springframework.data.redis"))
                .setLevel(ch.qos.logback.classic.Level.WARN);
        connectionFactory = new LettuceConnectionFactory("127.0.0.1",
                Integer.parseInt(System.getProperty("publicAccount.redisPort")));
        connectionFactory.afterPropertiesSet();
        redis = new StringRedisTemplate(connectionFactory);
        RedisOps redisOps = mock(RedisOps.class);
        when(redisOps.getStringRedisTemplate()).thenReturn(redis);
        store = new PublicRegistrationStateStore(redisOps, new ObjectMapper(),
                KeyringTestSupport.verification("public-account-isolated-test"));
    }

    /** 只移除本测试创建的键并释放连接。 */
    @AfterEach
    void tearDown() {
        for (String id : ids) {
            redis.delete(java.util.Arrays.asList(key(id), key(id) + ":code", key(id) + ":attempts"));
        }
        connectionFactory.destroy();
    }

    /** 验证码仅消费一次；同证明重试可继续，改密码或业务字段不能重用执行权。 */
    @Test
    void processingRetainsFixedProofAndRejectsChangedRequestWithoutResending() throws Exception {
        String id = create("registration");
        String browser = PublicAccountOpaqueCredential.generate();
        java.util.Map<String, Object> grant = store.bindBrowser(id, "tenant-test", "registration", browser).get();
        String csrf = (String) grant.get("csrfToken");
        String code = store.issueCode(id, "tenant-test", "a@example.test", "registration", "email").get();
        long ttl = redis.getExpire(key(id), java.util.concurrent.TimeUnit.MILLISECONDS);
        List<String> request = java.util.Arrays.asList("Test-Only-Password-2030", "terms-v1");
        PublicRegistrationStateStore.State first = store.claimProcessing(id, "tenant-test", "a@example.test", code,
                "registration", "email", request).get();
        assertThat(first.processing).isTrue();
        assertThat(redis.hasKey(key(id) + ":code")).isFalse();
        assertThat(store.issueCode(id, "tenant-test", "a@example.test", "registration", "email").isPresent()).isFalse();
        assertThat(store.consumeVerified(id, "tenant-test", "a@example.test", code, "registration", "email")).isEmpty();
        assertThat(store.claimProcessing(id, "tenant-test", "a@example.test", code, "registration", "email",
                java.util.Arrays.asList("Different-Test-Password-2030", "terms-v1"))).isEmpty();
        assertThat(store.claimProcessing(id, "tenant-test", "a@example.test", code, "registration", "email",
                java.util.Arrays.asList("Test-Only-Password-2030", "terms-v2"))).isEmpty();
        PublicRegistrationStateStore.State retry = store.claimProcessing(id, "tenant-test", "a@example.test", code,
                "registration", "email", request).get();
        assertThat(first.verifierSalt.equals(retry.verifierSalt)).isTrue();
        assertThat(first.requestVerifier.equals(retry.requestVerifier)).isTrue();
        assertThat(retry.expiresAt).isEqualTo(first.expiresAt);
        assertThat(redis.getExpire(key(id), java.util.concurrent.TimeUnit.MILLISECONDS)).isLessThanOrEqualTo(ttl);
        assertThat(store.claimBrowser(id, "tenant-test", "registration", browser, csrf, null, "SEND_CODE", true)).isEmpty();
        assertThat(store.claimBrowser(id, "tenant-test", "registration", browser, csrf, null, "COMPLETE", true)).isPresent();
        assertThat(store.claimBrowser(id, "tenant-test", "registration", PublicAccountOpaqueCredential.generate(),
                csrf, null, "COMPLETE", true)).isEmpty();
    }

    /** 直启密码注册在首次 COMPLETE 绑定账号，不创建验证码且同请求可重放。 */
    @Test
    void passwordRegistrationClaimsAtomicallyWithoutVerificationCode() throws Exception {
        String id = store.create("tenant-test", "password", "registration");
        ids.add(id);
        String browser = PublicAccountOpaqueCredential.generate();
        java.util.Map<String, Object> grant = store.bindBrowser(id, "tenant-test", "registration", browser).get();
        assertThat(grant.get("nextAction")).isEqualTo("COMPLETE");
        List<String> request = java.util.Arrays.asList("Test-Only-Password-2030", "terms-v1");

        assertThat(store.issueCode(id, "tenant-test", "alice", "registration", "password")).isEmpty();
        assertThat(redis.hasKey(key(id) + ":code")).isFalse();

        PublicRegistrationStateStore.State first = store.claimPasswordProcessing(id, "tenant-test",
                "alice", "registration", "password", request).get();
        assertThat(first.processing).isTrue();
        assertThat(store.claimPasswordProcessing(id, "tenant-test", "alice", "registration", "password",
                request)).isPresent();
        assertThat(store.claimPasswordProcessing(id, "tenant-test", "bob", "registration", "password",
                request)).isEmpty();
        assertThat(redis.hasKey(key(id) + ":code")).isFalse();
        assertThat(redis.hasKey(key(id) + ":attempts")).isFalse();
        assertThat(store.claimPasswordProcessing(id, "tenant-test", "alice", "registration", "password",
                java.util.Arrays.asList("Different-Test-Password-2030", "terms-v1"))).isEmpty();
        assertThat(store.claimPasswordProcessing(id, "tenant-test", "alice", "registration", "password",
                request)).isPresent();
    }

    @Test
    void resetProcessingKeepsSubjectVersionAndPasswordBindingForRetry() throws Exception {
        String id = store.createReset("tenant-test", "a@example.test", 42L, 3, "verified@example.test");
        ids.add(id);
        String code = store.issueCode(id, "tenant-test", "a@example.test", "password-reset", "email").get();
        List<String> fields = java.util.Arrays.asList("Test-Only-Password-2030", "REVOKE_REQUIRED_V1");
        PublicRegistrationStateStore.State first = store.claimProcessing(id, "tenant-test", "a@example.test", code,
                "password-reset", "email", fields).get();
        assertThat(first.processing).isTrue();
        assertThat(first.subjectId).isEqualTo(42L);
        assertThat(first.subjectVersion).isEqualTo(3);
        assertThat(redis.hasKey(key(id) + ":code")).isFalse();
        assertThat(store.issueCode(id, "tenant-test", "a@example.test", "password-reset", "email")).isEmpty();
        assertThat(store.claimProcessing(id, "tenant-test", "a@example.test", code, "password-reset", "email",
                java.util.Arrays.asList("Different-Test-Password-2030", "REVOKE_REQUIRED_V1"))).isEmpty();
        assertThat(store.claimProcessing(id, "tenant-test", "a@example.test", code, "password-reset", "email",
                java.util.Arrays.asList("Test-Only-Password-2030", "SKIP_REVOCATION"))).isEmpty();
        assertThat(store.claimProcessing(id, "tenant-test", "a@example.test", code,
                "password-reset", "email", fields).get().requestVerifier).isEqualTo(first.requestVerifier);
        ObjectMapper mapper = new ObjectMapper();
        com.fasterxml.jackson.databind.node.ObjectNode json = (com.fasterxml.jackson.databind.node.ObjectNode)
                mapper.readTree(redis.opsForValue().get(key(id)));
        json.put("subjectVersion", 4);
        redis.opsForValue().set(key(id), mapper.writeValueAsString(json), Duration.ofMinutes(1));
        assertThat(store.claimProcessing(id, "tenant-test", "a@example.test", code,
                "password-reset", "email", fields)).isEmpty();
    }

    /** 首次并发争用只能固定一份证明，不得覆盖胜者盐；慢速比较容量耗尽也不放行。 */
    @Test
    void concurrentProcessingCannotReplaceWinningProof() throws Exception {
        String id = create("registration");
        String code = store.issueCode(id, "tenant-test", "a@example.test", "registration", "email").get();
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            List<Callable<Optional<PublicRegistrationStateStore.State>>> calls = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                final String password = "Test-Only-Password-" + i;
                calls.add(() -> store.claimProcessing(id, "tenant-test", "a@example.test", code,
                        "registration", "email", java.util.Collections.singletonList(password)));
            }
            int winners = 0;
            for (Future<Optional<PublicRegistrationStateStore.State>> future : executor.invokeAll(calls)) {
                if (future.get().isPresent()) { winners++; }
            }
            assertThat(winners).isEqualTo(1);
            int accepted = 0;
            for (int i = 0; i < 2; i++) {
                if (store.claimProcessing(id, "tenant-test", "a@example.test", code, "registration", "email",
                        java.util.Collections.singletonList("Test-Only-Password-" + i)).isPresent()) { accepted++; }
            }
            assertThat(accepted).isEqualTo(1);
        } finally {
            executor.shutdownNow();
        }
    }

    /** 恢复主体和渠道摘要也在验证码密文内绑定，替换 Redis 字段不能迁移验证码授权。 */
    @Test
    void resetCodeAuthenticatesSubjectAndRecoveryChannel() throws Exception {
        String id = store.createReset("tenant-test", "a@example.test", 42L, 3, "verified@example.test");
        ids.add(id);
        PublicRegistrationStateStore.State state = store.resetState(id, "tenant-test", "a@example.test").get();
        assertThat(state.subjectId).isEqualTo(42L);
        assertThat(store.matchesRecoveryChannel(state, "verified@example.test")).isTrue();
        assertThat(store.matchesRecoveryChannel(state, "other@example.test")).isFalse();
        assertThat(store.resetState(id, "other-tenant", "a@example.test")).isEmpty();
        String code = store.issueCode(id, "tenant-test", "a@example.test", "password-reset", "email").get();
        ObjectMapper mapper = new ObjectMapper();
        com.fasterxml.jackson.databind.node.ObjectNode json = (com.fasterxml.jackson.databind.node.ObjectNode)
                mapper.readTree(redis.opsForValue().get(key(id)));
        json.put("subjectId", 43L);
        redis.opsForValue().set(key(id), mapper.writeValueAsString(json), Duration.ofMinutes(1));
        assertThat(store.consumeVerified(id, "tenant-test", "a@example.test", code,
                "password-reset", "email")).isEmpty();
    }

    /** 跨租户、用途、方式和标识均不能发码或消费合法流程。 */
    @Test
    void rejectsBindingChangesWithoutConsumingCode() {
        String id = create("registration");
        String code = store.issueCode(id, "tenant-test", "a@example.test", "registration", "email").get();
        assertThat(store.issueCode(id, "tenant-test", "a@example.test", "password-reset", "email").isPresent()).isFalse();
        assertThat(store.consumeVerified(id, "tenant-test", "a@example.test", code,
                "password-reset", "email").isPresent()).isFalse();
        assertThat(store.consumeVerified(id, "other-tenant", "a@example.test", code,
                "registration", "email").isPresent()).isFalse();
        assertThat(store.consumeVerified(id, "tenant-test", "b@example.test", code,
                "registration", "email").isPresent()).isFalse();
        assertThat(store.consumeVerified(id, "tenant-test", "a@example.test", code,
                "registration", "password").isPresent()).isFalse();
        assertThat(redis.hasKey(key(id) + ":attempts")).isFalse();
        assertThat(store.consumeVerified(id, "tenant-test", "a@example.test", code,
                "registration", "email").isPresent()).isTrue();
    }

    /** 重发不能重置累计错误或延长硬期限，第五次错误锁死流程。 */
    @Test
    void resendPreservesErrorsAndRemainingLifetime() throws Exception {
        String id = create("registration");
        store.issueCode(id, "tenant-test", "a@example.test", "registration", "email");
        redis.expire(key(id), Duration.ofSeconds(20));
        for (int attempt = 0; attempt < 4; attempt++) {
            assertThat(store.consumeVerified(id, "tenant-test", "a@example.test", "wrong",
                    "registration", "email").isPresent()).isFalse();
        }
        clearCooldown(id);
        assertThat(store.issueCode(id, "tenant-test", "a@example.test", "registration", "email").isPresent()).isTrue();
        assertThat(redis.getExpire(key(id))).isBetween(1L, 20L);
        assertThat(redis.getExpire(key(id) + ":code")).isBetween(1L, 20L);
        assertThat(redis.opsForValue().get(key(id) + ":attempts")).isEqualTo("4");
        store.consumeVerified(id, "tenant-test", "a@example.test", "wrong", "registration", "email");
        assertThat(redis.hasKey(key(id))).isFalse();
        assertThat(store.issueCode(id, "tenant-test", "a@example.test",
                "registration", "email").isPresent()).isFalse();
    }

    /** 六十四个同码请求只能有一次消费成功，后续重放全部拒绝。 */
    @Test
    void concurrentConsumptionSucceedsExactlyOnce() throws Exception {
        String id = create("registration");
        String code = store.issueCode(id, "tenant-test", "a@example.test", "registration", "email").get();
        ExecutorService executor = Executors.newFixedThreadPool(8);
        try {
            List<Callable<Boolean>> actions = new ArrayList<>();
            for (int count = 0; count < 64; count++) {
                actions.add(() -> store.consumeVerified(id, "tenant-test", "a@example.test", code,
                        "registration", "email").isPresent());
            }
            int successes = 0;
            for (Future<Boolean> result : executor.invokeAll(actions)) {
                if (result.get()) {
                    successes++;
                }
            }
            assertThat(successes).isEqualTo(1);
        } finally {
            executor.shutdownNow();
        }
    }

    /** 同流程的并发发码只预留一次；冷却与总发送预算均由权威快照约束。 */
    @Test
    void concurrentSendAndSendBudgetAreBounded() throws Exception {
        String id = create("registration");
        ExecutorService executor = Executors.newFixedThreadPool(8);
        try {
            List<Callable<Boolean>> actions = new ArrayList<>();
            for (int count = 0; count < 64; count++) {
                actions.add(() -> store.issueCode(id, "tenant-test", "a@example.test",
                        "registration", "email").isPresent());
            }
            int successes = 0;
            for (Future<Boolean> result : executor.invokeAll(actions)) {
                if (result.get()) {
                    successes++;
                }
            }
            assertThat(successes).isEqualTo(1);
        } finally {
            executor.shutdownNow();
        }
        for (int send = 0; send < 2; send++) {
            clearCooldown(id);
            assertThat(store.issueCode(id, "tenant-test", "a@example.test", "registration", "email").isPresent()).isTrue();
        }
        clearCooldown(id);
        assertThat(store.issueCode(id, "tenant-test", "a@example.test",
                "registration", "email").isPresent()).isFalse();
    }

    /** 测试推进冷却时钟，不改变硬截止或错误预算，避免使用长时间 sleep。 */
    private void clearCooldown(String id) throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        PublicRegistrationStateStore.State state = mapper.readValue(redis.opsForValue().get(key(id)),
                PublicRegistrationStateStore.State.class);
        state.nextSendAt = 0;
        Long ttl = redis.getExpire(key(id), java.util.concurrent.TimeUnit.MILLISECONDS);
        redis.opsForValue().set(key(id), mapper.writeValueAsString(state), Duration.ofMillis(ttl));
    }

    /** Cookie、CSRF、用途、租户和当前动作缺一不可；失败不能消耗正确票据。 */
    @Test
    void browserBindingsAndActionsAreAuthoritative() {
        String id = create("registration");
        String browser = PublicAccountOpaqueCredential.generate();
        java.util.Map<String, Object> initial = store.bindBrowser(id, "tenant-test", "registration", browser).get();
        String csrf = (String) initial.get("csrfToken");
        String ticket = (String) initial.get("actionTicket");
        assertThat(store.claimBrowser(id, "tenant-test", "password-reset", browser, csrf, ticket,
                "SEND_CODE", false).isPresent()).isFalse();
        assertThat(store.claimBrowser(id, "other-tenant", "registration", browser, csrf, ticket,
                "SEND_CODE", false).isPresent()).isFalse();
        assertThat(store.claimBrowser(id, "tenant-test", "registration", PublicAccountOpaqueCredential.generate(),
                csrf, ticket, "SEND_CODE", false).isPresent()).isFalse();
        assertThat(store.claimBrowser(id, "tenant-test", "registration", browser, PublicAccountOpaqueCredential.generate(),
                ticket, "SEND_CODE", false).isPresent()).isFalse();
        assertThat(store.claimBrowser(id, "tenant-test", "registration", browser, csrf, ticket,
                "COMPLETE", false).isPresent()).isFalse();
        assertThat(store.claimBrowser(id, "tenant-test", "registration", browser, csrf, ticket,
                "SEND_CODE", false).isPresent()).isTrue();
        assertThat(store.claimBrowser(id, "tenant-test", "registration", browser, csrf, ticket,
                "SEND_CODE", false).isPresent()).isFalse();
    }

    /** 恢复不需要旧票据，但必须持有 Cookie/CSRF，旋转后旧票据失效且 TTL 不续期。 */
    @Test
    void recoveryRotatesWithoutExtendingDeadline() {
        String id = create("registration");
        String browser = PublicAccountOpaqueCredential.generate();
        java.util.Map<String, Object> initial = store.bindBrowser(id, "tenant-test", "registration", browser).get();
        String csrf = (String) initial.get("csrfToken");
        String old = (String) initial.get("actionTicket");
        redis.expire(key(id), Duration.ofSeconds(20));
        assertThat(store.claimBrowser(id, "tenant-test", "registration", browser, null, null,
                "SEND_CODE", true).isPresent()).isFalse();
        java.util.Map<String, Object> recovered = store.claimBrowser(id, "tenant-test", "registration", browser,
                csrf, null, "SEND_CODE", true).get();
        assertThat(redis.getExpire(key(id))).isBetween(1L, 20L);
        assertThat(store.claimBrowser(id, "tenant-test", "registration", browser, csrf, old,
                "SEND_CODE", false).isPresent()).isFalse();
        assertThat(store.claimBrowser(id, "tenant-test", "registration", browser, csrf,
                (String) recovered.get("actionTicket"), "SEND_CODE", false).isPresent()).isTrue();
    }

    /** 同一浏览器动作凭证的六十四并发只能推进一次权威序号。 */
    @Test
    void browserTicketIsConsumedExactlyOnce() throws Exception {
        String id = create("registration");
        String browser = PublicAccountOpaqueCredential.generate();
        java.util.Map<String, Object> initial = store.bindBrowser(id, "tenant-test", "registration", browser).get();
        ExecutorService executor = Executors.newFixedThreadPool(8);
        try {
            List<Callable<Boolean>> actions = new ArrayList<>();
            for (int count = 0; count < 64; count++) {
                actions.add(() -> store.claimBrowser(id, "tenant-test", "registration", browser,
                        (String) initial.get("csrfToken"), (String) initial.get("actionTicket"),
                        "SEND_CODE", false).isPresent());
            }
            int successes = 0;
            for (Future<Boolean> result : executor.invokeAll(actions)) {
                if (result.get()) {
                    successes++;
                }
            }
            assertThat(successes).isEqualTo(1);
        } finally {
            executor.shutdownNow();
        }
    }

    /** 有效密文复制到另一流程也不得成为该流程的验证码证明。 */
    @Test
    void encryptedCodeCannotBeMovedBetweenFlows() {
        String first = create("registration");
        String second = create("registration");
        String code = store.issueCode(first, "tenant-test", "a@example.test", "registration", "email").get();
        store.issueCode(second, "tenant-test", "a@example.test", "registration", "email");
        redis.opsForValue().set(key(second) + ":code", redis.opsForValue().get(key(first) + ":code"),
                Duration.ofMinutes(1));
        assertThat(store.consumeVerified(second, "tenant-test", "a@example.test", code,
                "registration", "email").isPresent()).isFalse();
        assertThat(store.consumeVerified(first, "tenant-test", "a@example.test", code,
                "registration", "email").isPresent()).isTrue();
    }

    /** 创建并登记本测试专有的随机流程。 */
    private String create(String purpose) {
        String id = store.create("tenant-test", "email", purpose);
        ids.add(id);
        return id;
    }

    /** 与生产键布局一致，单流程多键位于一个 Redis Cluster 槽。 */
    private String key(String id) {
        return CacheKeyDefinition.AUTHORIZATION_CACHE_PREFIX + "public-registration:{" + id + "}";
    }
}
