package com.github.sparkzxl.oauth.administration.principal;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.Connection;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javax.sql.DataSource;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantAuthPolicyProjection;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantAuthPolicyProjectionProvider;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.email.TenantEmailSender;import com.github.sparkzxl.oauth.administration.principal.application.port.PublicAccountRecoveryContact;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter.DefaultPublicAccountBrowserAccess;
import com.github.sparkzxl.cache.redis.RedisOps;
import com.github.sparkzxl.oauth.bootstrap.IamServerApplication;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 显式开启的本机 ALTCHA 真实适配器链路验证；默认跳过。挑战签发、求解核验与 Redis 一次性消费
 * 全部走生产装配，仅邮件投递与恢复渠道使用捕获桩，不提供生产绕过。
 *
 * @author zhouxinlei
 * @since 2026-10-24
 */
@SpringBootTest(
        classes = IamServerApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "server.port=0",
                "spring.cloud.nacos.discovery.enabled=false",
                "spring.cloud.service-registry.auto-registration.enabled=false",
                "dubbo.enabled=false",
                "dubbo.registry.address=N/A",
                "dubbo.metadata-report.address=N/A",
                "dubbo.protocol.port=-1",
                "dubbo.application.qos-enable=false",
                "seata.enabled=false",
                "spark.iam.public-account.challenge.altcha.enabled=true",
                "spark.iam.public-account.challenge.altcha.secret=local-e2e-altcha-secret-0123456789abcdef",
                "spark.iam.public-account.challenge.altcha.maxnumber=5000",
                "spark.iam.public-account.challenge.altcha.expires-in-seconds=120",
                "spark.iam.public-account.http.allowed-origins[0]=http://localhost"
        })
@Import(PublicAccountAltchaLocalE2ETest.AltchaE2EAdaptersTestConfiguration.class)
@ActiveProfiles("local")
@EnabledIfEnvironmentVariable(named = "SPARK_PUBLIC_ALTCHA_E2E", matches = "true")
class PublicAccountAltchaLocalE2ETest {
    static {
        System.setProperty("csp.sentinel.log.dir", System.getProperty("java.io.tmpdir")
                + "/spark-public-altcha-e2e-sentinel-logs");
        System.setProperty("JM.LOG.PATH", System.getProperty("java.io.tmpdir")
                + "/spark-public-altcha-e2e-nacos-logs");
    }

    private static final String TENANT = "master";
    private static final String OLD_PASSWORD = "OldLocal!E2E-2026A";
    private static final String LOCAL_ORIGIN = "http://localhost:3000";
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final AtomicReference<String> DELIVERED_CODE = new AtomicReference<>();
    private static final AtomicInteger DELIVERY_COUNT = new AtomicInteger();

    @Autowired
    private TestRestTemplate http;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private DataSource dataSource;
    @Autowired
    private Environment environment;
    @Autowired
    private TenantEmailSender emailSender;
    @Autowired
    private TenantAuthPolicyProjectionProvider policyProvider;
    @Autowired
    private RedisOps redisOps;

    private final List<String> resetFlowIds = new ArrayList<>();
    private final List<Long> userIds = new ArrayList<>();
    private final List<String> identifiers = new ArrayList<>();
    private boolean policyCaptured;
    private Boolean originalResetEnabled;
    private Boolean originalRevokeSessionsAfterReset;
    private String originalPasswordResetMethods;

    @AfterEach
    void cleanup() {
        try {
            for (String resetFlowId : resetFlowIds) {
                jdbc.update("DELETE FROM sys_public_password_reset_revocation WHERE tenant_id=? AND flow_id=?",
                        TENANT, resetFlowId);
                jdbc.update("DELETE FROM sys_public_account_operation WHERE tenant_id=? AND purpose=? AND flow_id=?",
                        TENANT, "password-reset", resetFlowId);
            }
            for (int i = 0; i < userIds.size() && i < identifiers.size(); i++) {
                jdbc.update("DELETE FROM sys_users WHERE id=? AND tenant_id=? AND username=?",
                        userIds.get(i), TENANT, identifiers.get(i));
            }
        } finally {
            if (policyCaptured) {
                jdbc.update("UPDATE tenant_login_policy SET password_reset_enabled=?,"
                                + "revoke_sessions_after_reset=?,password_reset_methods=? WHERE tenant_id=?",
                        originalResetEnabled, originalRevokeSessionsAfterReset,
                        originalPasswordResetMethods, TENANT);
                policyProvider.evict(TENANT);
            }
            DELIVERED_CODE.set(null);
        }
    }

    @Test
    void altchaChallengeGatesCodeDeliveryAndRejectsTamperBindingAndReplay() throws Exception {
        requireLocalConnections();
        seedSubjectAndPolicy();
        DELIVERED_CODE.set(null);
        DELIVERY_COUNT.set(0);

        // 单个流程只有一次发码尝试（显式动作语义），正负例各用独立流程并分摊账号以避免限流短路。
        // 账号1 流程 A：正确求解放行并发码。
        Flow flowA = openFlow(identifiers.get(0));
        assertEquals(202, sendCode(flowA, solve(flowA.challengePayload)).getStatusCodeValue());
        assertEquals(1, DELIVERY_COUNT.get(), "solved challenge must deliver the code");

        // 账号1 流程 B：错解不得发码。
        Flow flowB = openFlow(identifiers.get(0));
        assertEquals(202, sendCode(flowB, wrongSolution(flowB.challengePayload)).getStatusCodeValue());
        assertEquals(1, DELIVERY_COUNT.get(), "wrong solution must not deliver");

        // 账号2 流程 C：正确求解放行并发码；流程 D 重放 C 的应答不得二次发码（绑定不符）。
        Flow flowC = openFlow(identifiers.get(1));
        String solvedC = solve(flowC.challengePayload);
        assertEquals(202, sendCode(flowC, solvedC).getStatusCodeValue());
        assertEquals(2, DELIVERY_COUNT.get(), "second subject's solved challenge must deliver");

        Flow flowD = openFlow(identifiers.get(1));
        assertEquals(202, sendCode(flowD, solvedC).getStatusCodeValue());
        assertEquals(2, DELIVERY_COUNT.get(), "cross-flow replay must not deliver");

        // 账号3 流程 E：篡改 challenge 字段（签名失配）不得发码。
        Flow flowE = openFlow(identifiers.get(2));
        assertEquals(202, sendCode(flowE, tamperSolution(flowE.challengePayload)).getStatusCodeValue());
        assertEquals(2, DELIVERY_COUNT.get(), "tampered payload must not deliver");
    }

    /** 已启动的独立重置流程及浏览器证明三件套。 */
    private static final class Flow {
        private final String identifier;
        private final String flowId;
        private final String csrf;
        private final String ticket;
        private final String cookiePair;
        private final String challengePayload;

        private Flow(String identifier, String flowId, String csrf, String ticket, String cookiePair,
                     String challengePayload) {
            this.identifier = identifier;
            this.flowId = flowId;
            this.csrf = csrf;
            this.ticket = ticket;
            this.cookiePair = cookiePair;
            this.challengePayload = challengePayload;
        }
    }

    private Flow openFlow(String identifierValue) {
        ResponseEntity<Map<String, Object>> start = startReset(identifierValue);
        assertEquals(Boolean.TRUE, start.getBody().get("challengeRequired"), "ALTCHA enabled must require challenge");
        resetFlowIds.add(required(start.getBody(), "resetId"));
        String extractedCookie = cookiePair(start.getHeaders());
        assertTrue(extractedCookie != null && !extractedCookie.isEmpty(),
                "start must issue browser cookie; set-cookie=" + start.getHeaders().get(HttpHeaders.SET_COOKIE));
        return new Flow(identifierValue, required(start.getBody(), "resetId"),
                required(start.getBody(), "csrfToken"), required(start.getBody(), "actionTicket"),
                extractedCookie, challengePayload(start.getBody()));
    }

    private ResponseEntity<Map<String, Object>> sendCode(Flow flow, String challengeResponse) {
        ResponseEntity<Map<String, Object>> response = exchange("/master/registration/password-reset/verification-code",
                body("identifier", flow.identifier, "resetId", flow.flowId, "challengeResponse", challengeResponse),
                browser(flow.cookiePair, flow.csrf, flow.ticket));
        assertEquals(202, response.getStatusCodeValue(),
                "send-code rejected: " + response.getStatusCodeValue() + " " + response.getBody());
        return response;
    }


    @Test
    void concurrentReplayConsumesExactlyOnceAndStartStaysBounded() throws Exception {
        requireLocalConnections();
        seedSubjectAndPolicy();
        DELIVERED_CODE.set(null);
        DELIVERY_COUNT.set(0);

        // 并发矩阵一：同一票据与同一已求解应答 24 路并发发码，CAS 票据认领与 Redis NX 消费叠加下
        // 恰好一次通过并投递，其余并发请求全部拒绝。
        Flow flowA = openFlow(identifiers.get(0));
        String solvedA = solve(flowA.challengePayload);
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(24);
        try {
            java.util.List<java.util.concurrent.Callable<Integer>> racers = new ArrayList<>();
            for (int i = 0; i < 24; i += 1) {
                racers.add(() -> exchange("/master/registration/password-reset/verification-code",
                        body("identifier", flowA.identifier, "resetId", flowA.flowId, "challengeResponse", solvedA),
                        browser(flowA.cookiePair, flowA.csrf, flowA.ticket)).getStatusCodeValue());
            }
            java.util.List<java.util.concurrent.Future<Integer>> results = pool.invokeAll(racers);
            int accepted = 0;
            int forbidden = 0;
            for (java.util.concurrent.Future<Integer> result : results) {
                int status = result.get();
                if (status == 202) {
                    accepted += 1;
                } else if (status == 403) {
                    forbidden += 1;
                } else {
                    assertEquals(202, status, "unexpected status in concurrent send race");
                }
            }
            assertTrue(accepted == 1, "exactly one concurrent request must pass, got " + accepted);
            assertTrue(forbidden == 23, "all other racers must be rejected, got " + forbidden);
            assertEquals(1, DELIVERY_COUNT.get(), "exactly one delivery in concurrent race");
            String consumeKey = CacheKeyDefinition.AUTHORIZATION_CACHE_PREFIX
                    + "public-account:challenge-consume:" + challengeHexOf(flowA.challengePayload);
            assertNotNull(redisOps.getStringRedisTemplate().opsForValue().get(consumeKey),
                    "challenge consumption key must exist exactly for the solved challenge");
        } finally {
            pool.shutdownNow();
        }

        // 并发矩阵二：同 IP 并发 start 24 路，受来源预算约束有界创建，Redis 流程状态总量与成功数一致。
        String boundedIdentifier = identifiers.get(1);
        pool = java.util.concurrent.Executors.newFixedThreadPool(24);
        try {
            long statesBefore = redisOps.getStringRedisTemplate()
                    .keys(CacheKeyDefinition.AUTHORIZATION_CACHE_PREFIX + "public-registration:*").size();
            java.util.List<java.util.concurrent.Callable<Integer>> starters = new ArrayList<>();
            for (int i = 0; i < 24; i += 1) {
                starters.add(() -> exchange("/master/registration/password-reset/start",
                        body("identifier", boundedIdentifier), bare()).getStatusCodeValue());
            }
            java.util.List<java.util.concurrent.Future<Integer>> results = pool.invokeAll(starters);
            int started = 0;
            int throttled = 0;
            for (java.util.concurrent.Future<Integer> result : results) {
                int status = result.get();
                if (status == 200) {
                    started += 1;
                } else if (status == 400 || status == 403 || status == 429) {
                    throttled += 1;
                } else {
                    assertEquals(200, status, "unexpected start status under concurrency");
                }
            }
            assertTrue(started <= 6, "start concurrency must be bounded by budget, got " + started);
            assertTrue(started >= 1, "at least one start must succeed within budget");
            assertEquals(24, started + throttled, "every concurrent start must get a deterministic result");
            long statesAfter = redisOps.getStringRedisTemplate()
                    .keys(CacheKeyDefinition.AUTHORIZATION_CACHE_PREFIX + "public-registration:*").size();
            assertTrue(statesAfter - statesBefore == started,
                    "flow state key count must equal successful starts: before=" + statesBefore
                            + " after=" + statesAfter + " started=" + started);
        } finally {
            pool.shutdownNow();
        }
    }

    /** 从挑战报文提取权威哈希，用于断言一次性消费键存在。 */
    private String challengeHexOf(String payload) throws Exception {
        return JSON.readTree(payload).get("challenge").asText();
    }

    private ResponseEntity<Map<String, Object>> startReset(String identifierValue) {
        ResponseEntity<Map<String, Object>> response = exchange("/master/registration/password-reset/start",
                body("identifier", identifierValue), bare());
        assertEquals(200, response.getStatusCodeValue(),
                "reset start rejected: " + response.getStatusCodeValue() + " " + response.getBody());
        return response;
    }

    /** 与浏览器 PoW 相同的求解：hex(SHA-256(salt + ":" + number)) 命中 challenge。 */
    private static String solve(String payload) throws Exception {
        JsonNode node = JSON.readTree(payload);
        String salt = node.get("salt").asText();
        String target = node.get("challenge").asText();
        long max = node.get("maxnumber").asLong();
        for (long number = 0; number <= max; number++) {
            if (target.equals(sha256Hex(salt + ":" + number))) {
                ((com.fasterxml.jackson.databind.node.ObjectNode) node).put("number", number);
                return Base64.getEncoder().encodeToString(node.toString().getBytes(StandardCharsets.UTF_8));
            }
        }
        throw new AssertionError("challenge not solvable within maxnumber=" + max);
    }

    /** 保持合法 Base64 但破坏签名的应答：改动 challenge 字段而不重签。 */
    private static String tamperSolution(String payload) throws Exception {
        JsonNode node = JSON.readTree(payload);
        ((com.fasterxml.jackson.databind.node.ObjectNode) node).put("challenge",
                "ffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff");
        ((com.fasterxml.jackson.databind.node.ObjectNode) node).put("number", 1L);
        return Base64.getEncoder().encodeToString(node.toString().getBytes(StandardCharsets.UTF_8));
    }

    /** 签名有效但哈希不命中的错解：number 取求解空间内的非原像值。 */
    private static String wrongSolution(String payload) throws Exception {
        JsonNode node = JSON.readTree(payload);
        String salt = node.get("salt").asText();
        String target = node.get("challenge").asText();
        long max = node.get("maxnumber").asLong();
        long wrong = max;
        while (wrong >= 0 && target.equals(sha256Hex(salt + ":" + wrong))) {
            wrong--;
        }
        ((com.fasterxml.jackson.databind.node.ObjectNode) node).put("number", wrong);
        return Base64.getEncoder().encodeToString(node.toString().getBytes(StandardCharsets.UTF_8));
    }

    private String challengePayload(Map<String, Object> startBody) {
        Object challenge = startBody.get("challenge");
        assertTrue(challenge instanceof Map, "start must inline the altcha challenge");
        Object payload = ((Map<?, ?>) challenge).get("payload");
        assertTrue(payload instanceof String && !((String) payload).isEmpty());
        return (String) payload;
    }

    private static String sha256Hex(String value) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder(digest.length * 2);
        for (byte item : digest) {
            hex.append(Character.forDigit((item >> 4) & 0xF, 16)).append(Character.forDigit(item & 0xF, 16));
        }
        return hex.toString();
    }

    /** 写入临时数据前，确认有效配置只指向已授权的本机服务。 */
    private void requireLocalConnections() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            String url = connection.getMetaData().getURL();
            assertTrue(url.startsWith("jdbc:mysql://127.0.0.1:3306/apollo_dev_iam?")
                            || url.startsWith("jdbc:mysql://localhost:3306/apollo_dev_iam?"),
                    "E2E requires the authorized local MySQL database");
        }
        String redisHost = environment.getProperty("spring.redis.host", "localhost");
        assertTrue("localhost".equals(redisHost) || "127.0.0.1".equals(redisHost),
                "E2E requires local Redis");
        assertEquals("6379", environment.getProperty("spring.redis.port", "6379"));
        assertEquals("4", environment.getProperty("spring.redis.database"));
        assertEquals("127.0.0.1:8848", environment.getProperty("nacos.url"));
    }

    private void seedSubjectAndPolicy() {
        originalResetEnabled = jdbc.queryForObject(
                "SELECT password_reset_enabled FROM tenant_login_policy WHERE tenant_id=?", Boolean.class, TENANT);
        originalRevokeSessionsAfterReset = jdbc.queryForObject(
                "SELECT revoke_sessions_after_reset FROM tenant_login_policy WHERE tenant_id=?",
                Boolean.class, TENANT);
        originalPasswordResetMethods = jdbc.queryForObject(
                "SELECT password_reset_methods FROM tenant_login_policy WHERE tenant_id=?",
                String.class, TENANT);
        policyCaptured = true;
        long stamp = System.currentTimeMillis();
        String encoded = new BCryptPasswordEncoder().encode(OLD_PASSWORD);
        for (int i = 0; i < 3; i++) {
            String identifierValue = "public-altcha-e2e-" + i + "-" + Long.toString(stamp, 36)
                    + "@example-invalid.test";
            Long newUserId = jdbc.queryForObject("SELECT COALESCE(MAX(id),0)+1 FROM sys_users", Long.class);
            jdbc.update("INSERT INTO sys_users (id,tenant_id,user_code,user_type,rbac_model,username,name,password,"
                            + "email,email_verified,status,position_status,is_delete,version,credential_generation,"
                            + "created_at,created_by) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    newUserId, TENANT, "PUBALTCHA" + Long.toString(newUserId, 36).toUpperCase(), "system", "RBAC0",
                    identifierValue, "Public Altcha Local E2E", encoded, identifierValue, Boolean.TRUE, Boolean.TRUE, 1,
                    Boolean.FALSE, 0, 1L, LocalDateTime.now(), 0L);
            userIds.add(newUserId);
            identifiers.add(identifierValue);
        }
        jdbc.update("UPDATE tenant_login_policy SET password_reset_enabled=1,revoke_sessions_after_reset=1,"
                + "password_reset_methods='email' WHERE tenant_id=?", TENANT);
        policyProvider.evict(TENANT);
        TenantAuthPolicyProjection projection = policyProvider.projection(TENANT);
        assertTrue(projection.tenantEnabled(), "local E2E requires an enabled tenant projection");
        assertTrue(Boolean.TRUE.equals(projection.loginPolicy().getPasswordResetEnabled()));
    }

    private ResponseEntity<Map<String, Object>> exchange(String path, Map<String, Object> body,
                                                         HttpHeaders headers) {
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));
        ResponseEntity<Map<String, Object>> response = http.exchange(path, HttpMethod.POST,
                new HttpEntity<>(body, headers),
                new ParameterizedTypeReference<Map<String, Object>>() { });
        if (response.getBody() != null && response.getBody().get("result") instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> result = (Map<String, Object>) response.getBody().get("result");
            return ResponseEntity.status(response.getStatusCodeValue()).headers(response.getHeaders()).body(result);
        }
        return response;
    }

    private HttpHeaders browser(String cookiePair, String csrf, String ticket) {
        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.ORIGIN, LOCAL_ORIGIN);
        headers.add("Sec-Fetch-Site", "same-origin");
        if (cookiePair != null) {
            // 服务端按部署形态决定 Cookie 名（HTTPS 下 __Host- 前缀，本地 HTTP 回退裸名），
            // 回发必须沿用签发时的名字。
            headers.add(HttpHeaders.COOKIE, cookiePair);
        }
        headers.add(DefaultPublicAccountBrowserAccess.CSRF_HEADER, csrf);
        if (ticket != null) {
            headers.add(DefaultPublicAccountBrowserAccess.TICKET_HEADER, ticket);
        }
        return headers;
    }

    private HttpHeaders bare() {
        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.ORIGIN, LOCAL_ORIGIN);
        headers.add("Sec-Fetch-Site", "same-origin");
        return headers;
    }

    /** 从 Set-Cookie 提取签发的 name=value 对；HTTPS 与本地 HTTP 的 Cookie 名不同，必须原样回发。 */
    private String cookiePair(HttpHeaders responseHeaders) {
        List<String> values = responseHeaders.get(HttpHeaders.SET_COOKIE);
        if (values == null) {
            return null;
        }
        for (String name : new String[]{DefaultPublicAccountBrowserAccess.COOKIE_NAME,
                DefaultPublicAccountBrowserAccess.HTTP_COOKIE_NAME}) {
            for (String value : values) {
                if (value.startsWith(name + "=")) {
                    int end = value.indexOf(';');
                    return end < 0 ? value : value.substring(0, end);
                }
            }
        }
        return null;
    }

    private static String required(Map<String, Object> body, String key) {
        Object value = body.get(key);
        assertTrue(value != null && !value.toString().isEmpty(), key + " must be present");
        return value.toString();
    }

    private static Map<String, Object> body(Object... pairs) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put((String) pairs[i], pairs[i + 1]);
        }
        return map;
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class AltchaE2EAdaptersTestConfiguration {
        /** 明文恢复渠道仅对本测试构造的合成主体可用。 */
        @Bean
        @org.springframework.context.annotation.Primary
        public PublicAccountRecoveryContact altchaE2ERecoveryContact(JdbcTemplate jdbc) {
            return (tenant, subjectId) -> {
                List<String> emails = jdbc.queryForList("SELECT email FROM sys_users WHERE tenant_id=? AND id=?"
                                + " AND email_verified=1 AND status=1 AND is_delete=0",
                        String.class, tenant, subjectId);
                return emails.isEmpty() ? java.util.Optional.empty() : java.util.Optional.of(emails.get(0));
            };
        }

        /** 捕获验证码投递；断言用静态引用。 */
        @Bean
        @org.springframework.context.annotation.Primary
        public TenantEmailSender altchaE2ECapturingEmailSender() {
            return new TenantEmailSender(null, null) {
                @Override
                public void sendVerificationCode(String tenantId, String address, String code) {
                    DELIVERED_CODE.set(code);
                    DELIVERY_COUNT.incrementAndGet();
                }
            };
        }
    }
}
