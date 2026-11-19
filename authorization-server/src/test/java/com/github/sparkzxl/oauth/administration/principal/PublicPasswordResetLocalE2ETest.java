package com.github.sparkzxl.oauth.administration.principal;

import com.github.sparkzxl.iam.core.user.CredentialGenerationValidator;
import com.github.sparkzxl.iam.server.authentication.CredentialVerificationRequest;
import com.github.sparkzxl.iam.server.authentication.CredentialVerificationResult;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.cache.redis.RedisOps;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;
import com.github.sparkzxl.security.keyring.api.VerificationSecretCipher;
import java.time.LocalDateTime;
import java.time.Duration;
import java.sql.Connection;
import javax.sql.DataSource;
import org.springframework.core.env.Environment;
import java.util.Collections;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicInteger;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantAuthPolicyProjection;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantAuthPolicyProjectionProvider;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.email.TenantEmailSender;
import com.github.sparkzxl.oauth.administration.principal.application.model.PublicAccountChallengeVO;
import com.github.sparkzxl.oauth.administration.principal.application.port.PublicAccountChallengeVerifier;
import com.github.sparkzxl.oauth.administration.principal.application.port.PublicAccountRecoveryContact;
import com.github.sparkzxl.oauth.administration.principal.application.port.PublicPasswordResetCredentialRevoker;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter.AdministrationCredentialVerificationAuthenticator;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter.DefaultPublicAccountBrowserAccess;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.job.PublicPasswordResetRevocationDispatcher;
import com.github.sparkzxl.oauth.bootstrap.IamServerApplication;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 显式开启的本机公开重置链路验证；默认跳过，不提供生产挑战或邮件绕过。
 *
 * @author zhouxinlei
 * @since 2026-10-20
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
                "spark.iam.public-account.credential-generation.enabled=true",
                "spark.iam.public-account.revocation.enabled=true",
                "spark.iam.public-account.revocation.lease-seconds=30",
                "spark.iam.public-account.revocation.retry-delay-seconds=1",
                "spark.iam.public-account.revocation.poll-delay-millis=60000",
                "spark.iam.public-account.http.allowed-origins[0]=http://localhost"
        })
@Import(PublicPasswordResetLocalE2ETest.LocalE2EAdaptersTestConfiguration.class)
@ActiveProfiles("local")
@EnabledIfEnvironmentVariable(named = "SPARK_PUBLIC_RESET_E2E", matches = "true")
class PublicPasswordResetLocalE2ETest {
    static {
        // Nacos Logback adapter defaults to ${user.home}/logs and can fail in restricted local runs.
        System.setProperty("csp.sentinel.log.dir", System.getProperty("java.io.tmpdir")
                + "/spark-public-reset-e2e-sentinel-logs");
        System.setProperty("JM.LOG.PATH", System.getProperty("java.io.tmpdir")
                + "/spark-public-reset-e2e-nacos-logs");
    }

    private static final String TENANT = "master";
    private static final String OLD_PASSWORD = "OldLocal!E2E-2026A";
    private static final String NEW_PASSWORD = "NewLocal!E2E-2026B";
    private static final String CHALLENGE = "local-test-challenge";
    private static final String LOCAL_ORIGIN = "http://localhost:3000";
    private static final AtomicReference<String> DELIVERED_CODE = new AtomicReference<>();
    private static final AtomicInteger DELIVERY_COUNT = new AtomicInteger();

    @Autowired
    private TestRestTemplate http;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private RedisOps redisOps;
    @Autowired
    private VerificationSecretCipher verificationSecretCipher;
    @Autowired
    private DataSource dataSource;
    @Autowired
    private Environment environment;
    @Autowired
    private PublicAccountRecoveryContact recoveryContact;
    @Autowired
    private PublicAccountChallengeVerifier challengeVerifier;
    @Autowired
    private TenantEmailSender emailSender;
    @Autowired
    private TenantAuthPolicyProjectionProvider policyProvider;
    @Autowired
    private AdministrationCredentialVerificationAuthenticator authenticator;
    @Autowired
    private CredentialGenerationValidator generationValidator;
    @Autowired
    private PublicPasswordResetCredentialRevoker revoker;
    @Autowired
    private PublicPasswordResetRevocationDispatcher dispatcher;

    private final List<String> resetFlowIds = new ArrayList<>();
    private Long userId;
    private String identifier;
    private String appId;
    private Long securityPolicyId;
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
            if (userId != null) {
                jdbc.update("DELETE FROM sys_users WHERE id=? AND tenant_id=? AND username=?",
                        userId, TENANT, identifier);
            }
            if (securityPolicyId != null) {
                jdbc.update("DELETE FROM sys_application_security_policy WHERE id=? AND tenant_id=? AND app_id=?",
                        securityPolicyId, TENANT, appId);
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
    void resetWaitsForRevocationThenRejectsOldCredentialAndAcceptsNewPassword() throws Exception {
        requireLocalConnections();
        seedSubjectAndPolicy();
        assertEquals(identifier, recoveryContact.verifiedEmail(TENANT, userId).orElse(null),
                "the synthetic subject must have a test-only recovery contact");
        assertTrue(challengeVerifier.verify(TENANT, "password-reset", "fixture", "SEND_CODE", CHALLENGE, "127.0.0.1"));
        emailSender.sendVerificationCode(TENANT, identifier, "adapter-check");
        assertEquals("adapter-check", DELIVERED_CODE.get());
        DELIVERED_CODE.set(null);
        assertTrue(revoker.available(), "local E2E requires the online generation revoker");

        CredentialVerificationResult oldLogin = authenticate(OLD_PASSWORD);
        assertTrue(oldLogin.isAuthenticated());
        assertNotNull(oldLogin.identity());
        assertEquals(Long.valueOf(1L), oldLogin.identity().credentialGeneration());

        ResponseEntity<Map<String, Object>> start = exchange("/master/registration/password-reset/start",
                body("identifier", identifier), bare());
        assertEquals(200, start.getStatusCodeValue());
        String resetId = required(start.getBody(), "resetId");
        resetFlowIds.add(resetId);
        String cookie = cookiePair(start.getHeaders());
        String csrf = required(start.getBody(), "csrfToken");
        String sendTicket = required(start.getBody(), "actionTicket");

        ResponseEntity<Map<String, Object>> send = exchange("/master/registration/password-reset/verification-code",
                body("identifier", identifier, "resetId", resetId, "challengeResponse", CHALLENGE),
                browser(cookie, csrf, sendTicket));
        assertEquals(202, send.getStatusCodeValue());
        assertNotNull(DELIVERED_CODE.get(), "local mail capture must receive the issued code");
        String completeTicket = required(send.getBody(), "actionTicket");

        ResponseEntity<Map<String, Object>> complete = exchange("/master/registration/password-reset/complete",
                body("identifier", identifier, "resetId", resetId, "verificationCode", DELIVERED_CODE.get(),
                        "password", NEW_PASSWORD),
                browser(cookie, csrf, completeTicket));
        assertEquals(200, complete.getStatusCodeValue());
        assertEquals("PASSWORD_RESET_PENDING", complete.getBody().get("status"));
        assertEquals("WAIT_FOR_REVOCATION", complete.getBody().get("nextAction"));
        assertEquals("PENDING", revocationStatus(resetId));

        assertEquals("COMPLETED", dispatchOutcome(resetId));
        assertEquals("COMPLETED", revocationStatus(resetId));
        assertEquals("NOT_CLAIMED", dispatchOutcome(resetId));
        assertEquals(Integer.valueOf(1), jdbc.queryForObject(
                "SELECT attempt_count FROM sys_public_password_reset_revocation WHERE tenant_id=? AND flow_id=?",
                Integer.class, TENANT, resetId));

        ResponseEntity<Map<String, Object>> recover = exchange("/master/registration/password-reset/recover",
                body("flowId", resetId, "action", "COMPLETE"), browser(cookie, csrf, null));
        assertEquals(200, recover.getStatusCodeValue());
        assertEquals("PASSWORD_RESET_COMPLETED", recover.getBody().get("status"));
        assertEquals("LOGIN", recover.getBody().get("nextAction"));

        ResponseEntity<Map<String, Object>> repeatedRecover = exchange("/master/registration/password-reset/recover",
                body("flowId", resetId, "action", "COMPLETE"), browser(cookie, csrf, null));
        assertEquals(200, repeatedRecover.getStatusCodeValue());
        assertEquals("PASSWORD_RESET_COMPLETED", repeatedRecover.getBody().get("status"));
        assertEquals(Long.valueOf(2L), jdbc.queryForObject(
                "SELECT credential_generation FROM sys_users WHERE tenant_id=? AND id=?",
                Long.class, TENANT, userId), "recovery must not repeat the password write");

        assertFalse(authenticate(OLD_PASSWORD).isAuthenticated(), "the pre-reset password must fail");
        CredentialVerificationResult newLogin = authenticate(NEW_PASSWORD);
        assertTrue(newLogin.isAuthenticated());
        assertEquals(Long.valueOf(2L), newLogin.identity().credentialGeneration());
        assertTrue(generationValidator.isCurrent(newLogin.identity()));
        assertFalse(generationValidator.isCurrent(oldLogin.identity()));
    }

    @Test
    void rejectedBrowserProofsAndReplayedTicketsNeverDeliverOrChangeCredentials() throws Exception {
        requireLocalConnections();
        seedSubjectAndPolicy();
        Map<String, Object> startBody = body("identifier", identifier);
        HttpHeaders crossOrigin = bare();
        crossOrigin.set(HttpHeaders.ORIGIN, "https://untrusted.example-invalid.test");
        assertEquals(403, exchange("/master/registration/password-reset/start", startBody, crossOrigin)
                .getStatusCodeValue());
        HttpHeaders missingOrigin = bare();
        missingOrigin.remove(HttpHeaders.ORIGIN);
        assertEquals(403, exchange("/master/registration/password-reset/start", startBody, missingOrigin)
                .getStatusCodeValue());
        HttpHeaders crossSite = bare();
        crossSite.set("Sec-Fetch-Site", "cross-site");
        assertEquals(403, exchange("/master/registration/password-reset/start", startBody, crossSite)
                .getStatusCodeValue());

        ResponseEntity<Map<String, Object>> first = exchange("/master/registration/password-reset/start",
                startBody, bare());
        assertEquals(200, first.getStatusCodeValue());
        String firstId = required(first.getBody(), "resetId");
        resetFlowIds.add(firstId);
        String firstCookie = cookiePair(first.getHeaders());
        String firstCsrf = required(first.getBody(), "csrfToken");
        String firstTicket = required(first.getBody(), "actionTicket");
        Map<String, Object> sendBody = body("identifier", identifier, "resetId", firstId,
                "challengeResponse", CHALLENGE);
        String sendPath = "/master/registration/password-reset/verification-code";
        assertEquals(403, exchange(sendPath, sendBody, browser(firstCookie, "invalid-csrf", firstTicket))
                .getStatusCodeValue());
        assertEquals(403, exchange(sendPath, sendBody, bare()).getStatusCodeValue());
        HttpHeaders duplicateCsrf = browser(firstCookie, firstCsrf, firstTicket);
        duplicateCsrf.add(DefaultPublicAccountBrowserAccess.CSRF_HEADER, firstCsrf);
        assertEquals(403, exchange(sendPath, sendBody, duplicateCsrf).getStatusCodeValue());

        ResponseEntity<Map<String, Object>> second = exchange("/master/registration/password-reset/start",
                startBody, bare());
        assertEquals(200, second.getStatusCodeValue());
        String secondId = required(second.getBody(), "resetId");
        resetFlowIds.add(secondId);
        String secondCookie = cookiePair(second.getHeaders());
        String secondCsrf = required(second.getBody(), "csrfToken");
        Map<String, Object> secondBody = body("identifier", identifier, "resetId", secondId,
                "challengeResponse", CHALLENGE);
        assertEquals(403, exchange(sendPath, secondBody, browser(secondCookie, secondCsrf, firstTicket))
                .getStatusCodeValue(), "a valid ticket must remain bound to its original flow");
        assertEquals(0, DELIVERY_COUNT.get(), "rejected browser proofs must not deliver mail");

        // 正确证明仍可执行一次；重放原票据不能再次投递。
        assertEquals(202, exchange(sendPath, sendBody, browser(firstCookie, firstCsrf, firstTicket))
                .getStatusCodeValue());
        assertNotNull(DELIVERED_CODE.get());
        assertEquals(1, DELIVERY_COUNT.get());
        assertEquals(403, exchange(sendPath, sendBody, browser(firstCookie, firstCsrf, firstTicket))
                .getStatusCodeValue());
        assertEquals(1, DELIVERY_COUNT.get(), "a replay must not redeliver the code");

        // 已授权浏览器仍须通过挑战，统一 202 响应不能被当作实际投递证据。
        secondBody.put("challengeResponse", "invalid-challenge");
        assertEquals(202, exchange(sendPath, secondBody,
                browser(secondCookie, secondCsrf, required(second.getBody(), "actionTicket")))
                .getStatusCodeValue());
        assertEquals(1, DELIVERY_COUNT.get(), "a rejected challenge must not deliver mail");
        assertEquals(Long.valueOf(1L), jdbc.queryForObject(
                "SELECT credential_generation FROM sys_users WHERE tenant_id=? AND id=?",
                Long.class, TENANT, userId));
        assertTrue(authenticate(OLD_PASSWORD).isAuthenticated());
        assertFalse(authenticate(NEW_PASSWORD).isAuthenticated());
        for (String flow : resetFlowIds) {
            assertEquals(Integer.valueOf(0), jdbc.queryForObject(
                    "SELECT COUNT(*) FROM sys_public_account_operation WHERE tenant_id=? AND purpose=? AND flow_id=?",
                    Integer.class, TENANT, "password-reset", flow));
            assertEquals(Integer.valueOf(0), jdbc.queryForObject(
                    "SELECT COUNT(*) FROM sys_public_password_reset_revocation WHERE tenant_id=? AND flow_id=?",
                    Integer.class, TENANT, flow));
        }
    }

    @Test
    void expiredFlowIsIsolatedFromAnIndependentSecondTab() throws Exception {
        requireLocalConnections();
        seedSubjectAndPolicy();
        CredentialVerificationResult existingLogin = authenticate(OLD_PASSWORD);
        assertTrue(existingLogin.isAuthenticated());
        assertEquals(Long.valueOf(1L), existingLogin.identity().credentialGeneration());

        ResponseEntity<Map<String, Object>> first = exchange("/master/registration/password-reset/start",
                body("identifier", identifier), bare());
        assertEquals(200, first.getStatusCodeValue());
        String firstId = required(first.getBody(), "resetId");
        resetFlowIds.add(firstId);
        String firstCookie = cookiePair(first.getHeaders());
        String firstCsrf = required(first.getBody(), "csrfToken");
        Map<String, Object> firstBody = body("identifier", identifier, "resetId", firstId,
                "challengeResponse", CHALLENGE);
        ResponseEntity<Map<String, Object>> firstSend = exchange(
                "/master/registration/password-reset/verification-code", firstBody,
                browser(firstCookie, firstCsrf, required(first.getBody(), "actionTicket")));
        assertEquals(202, firstSend.getStatusCodeValue());
        String firstCode = DELIVERED_CODE.get();
        assertNotNull(firstCode);
        String firstCompleteTicket = required(firstSend.getBody(), "actionTicket");

        ResponseEntity<Map<String, Object>> second = exchange("/master/registration/password-reset/start",
                body("identifier", identifier), bare());
        assertEquals(200, second.getStatusCodeValue());
        String secondId = required(second.getBody(), "resetId");
        resetFlowIds.add(secondId);
        String secondCookie = cookiePair(second.getHeaders());
        String secondCsrf = required(second.getBody(), "csrfToken");
        Map<String, Object> secondBody = body("identifier", identifier, "resetId", secondId,
                "challengeResponse", CHALLENGE);
        ResponseEntity<Map<String, Object>> secondSend = exchange(
                "/master/registration/password-reset/verification-code", secondBody,
                browser(secondCookie, secondCsrf, required(second.getBody(), "actionTicket")));
        assertEquals(202, secondSend.getStatusCodeValue());
        assertEquals(2, DELIVERY_COUNT.get());
        String secondCode = DELIVERED_CODE.get();
        assertNotNull(secondCode);
        String secondCompleteTicket = required(secondSend.getBody(), "actionTicket");
        assertTrue(redisOps.getStringRedisTemplate().hasKey(flowKey(secondId)));
        assertTrue(redisOps.getStringRedisTemplate().hasKey(flowKey(secondId) + ":code"));
        JsonNode secondState = new ObjectMapper().readTree(redisOps.getStringRedisTemplate()
                .opsForValue().get(flowKey(secondId)));
        assertEquals(userId, Long.valueOf(secondState.get("subjectId").asLong()));
        assertTrue(secondState.hasNonNull("recoveryChannelHash"));
        assertFalse(secondState.get("processing").asBoolean());
        assertEquals("COMPLETE", secondState.get("ticketAction").asText());
        JsonNode secondEnvelope = new ObjectMapper().readTree(verificationSecretCipher.decrypt(
                redisOps.getStringRedisTemplate().opsForValue().get(flowKey(secondId) + ":code")));
        assertTrue(secondEnvelope.isArray());
        assertEquals(secondId, secondEnvelope.get(1).asText());
        assertEquals(secondCode, secondEnvelope.get(secondEnvelope.size() - 1).asText());
        Long currentVersion = jdbc.queryForObject(
                "SELECT version FROM sys_users WHERE tenant_id=? AND id=?", Long.class, TENANT, userId);
        assertEquals(Long.valueOf(0L), currentVersion);
        assertEquals(currentVersion, Long.valueOf(secondState.get("subjectVersion").asLong()));

        Map<String, Object> secondComplete = body("identifier", identifier, "resetId", secondId,
                "verificationCode", secondCode, "password", NEW_PASSWORD);
        ResponseEntity<Map<String, Object>> complete = exchange(
                "/master/registration/password-reset/complete", secondComplete,
                browser(secondCookie, secondCsrf, secondCompleteTicket));
        assertEquals(200, complete.getStatusCodeValue());
        assertEquals("PASSWORD_RESET_PENDING", complete.getBody().get("status"));
        assertEquals("WAIT_FOR_REVOCATION", complete.getBody().get("nextAction"));
        assertEquals("COMPLETED", dispatchOutcome(secondId));

        expireFlow(firstId);
        Map<String, Object> firstComplete = body("identifier", identifier, "resetId", firstId,
                "verificationCode", firstCode, "password", NEW_PASSWORD);
        assertEquals(403, exchange("/master/registration/password-reset/complete", firstComplete,
				browser(firstCookie, firstCsrf, firstCompleteTicket))
                .getStatusCodeValue());

        assertEquals(Integer.valueOf(0), jdbc.queryForObject(
                "SELECT COUNT(*) FROM sys_public_account_operation WHERE tenant_id=? AND purpose=? AND flow_id=?",
                Integer.class, TENANT, "password-reset", firstId));
        assertEquals(Integer.valueOf(0), jdbc.queryForObject(
                "SELECT COUNT(*) FROM sys_public_password_reset_revocation WHERE tenant_id=? AND flow_id=?",
                Integer.class, TENANT, firstId));
        assertEquals(Integer.valueOf(1), jdbc.queryForObject(
                "SELECT COUNT(*) FROM sys_public_password_reset_revocation WHERE tenant_id=? AND flow_id=?",
                Integer.class, TENANT, secondId));
        assertEquals(Long.valueOf(2L), jdbc.queryForObject(
                "SELECT credential_generation FROM sys_users WHERE tenant_id=? AND id=?",
                Long.class, TENANT, userId));
        assertFalse(authenticate(OLD_PASSWORD).isAuthenticated());
        assertTrue(authenticate(NEW_PASSWORD).isAuthenticated());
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

    private String dispatchOutcome(String resetId) {
        return dispatcher.dispatch(TENANT, resetId).name();
    }

    /** 与生产状态键布局保持一致；测试只使自身创建的流程提前过期。 */
    private void expireFlow(String resetId) {
        assertTrue(redisOps.getStringRedisTemplate()
                .expire(flowKey(resetId), Duration.ZERO));
    }

    private String flowKey(String resetId) {
        return CacheKeyDefinition.AUTHORIZATION_CACHE_PREFIX + "public-registration:{" + resetId + "}";
    }

    private CredentialVerificationResult authenticate(String password) {
        RegisteredClient client = RegisteredClient.builder(appId)
                .attributes(Collections.singletonMap("tenant_id", TENANT)).build();
        return authenticator.authenticate(new CredentialVerificationRequest(client, identifier, password));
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
        DELIVERED_CODE.set(null);
        DELIVERY_COUNT.set(0);
        identifier = "public-reset-e2e-" + Long.toString(System.currentTimeMillis(), 36) + "@example-invalid.test";
        appId = "public-reset-e2e-" + Long.toString(System.currentTimeMillis(), 36);
        securityPolicyId = jdbc.queryForObject(
                "SELECT COALESCE(MAX(id),0)+1 FROM sys_application_security_policy", Long.class);
        jdbc.update("INSERT INTO sys_application_security_policy (id,tenant_id,app_id,client_auth_max_attempts,"
                        + "credential_auth_max_attempts,attempt_window_seconds,lock_duration_seconds,"
                        + "created_at,created_by,updated_at,updated_by) VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                securityPolicyId, TENANT, appId, 5, 5, 60, 60, LocalDateTime.now(), 0L, LocalDateTime.now(), 0L);
        String encoded = new BCryptPasswordEncoder().encode(OLD_PASSWORD);
        userId = jdbc.queryForObject("SELECT COALESCE(MAX(id),0)+1 FROM sys_users", Long.class);
        jdbc.update("INSERT INTO sys_users (id,tenant_id,user_code,user_type,rbac_model,username,name,password,"
                        + "email,email_verified,status,position_status,is_delete,version,credential_generation,"
                        + "created_at,created_by) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                userId, TENANT, "PUBRESET" + Long.toString(userId, 36).toUpperCase(), "system", "RBAC0",
                identifier, "Public Reset Local E2E", encoded, identifier, Boolean.TRUE, Boolean.TRUE, 1,
                Boolean.FALSE, 0, 1L, LocalDateTime.now(), 0L);
        jdbc.update("UPDATE tenant_login_policy SET password_reset_enabled=1,revoke_sessions_after_reset=1,"
                + "password_reset_methods='email' WHERE tenant_id=?", TENANT);
        policyProvider.evict(TENANT);
        TenantAuthPolicyProjection projection = policyProvider.projection(TENANT);
        assertTrue(projection.tenantEnabled(), "local E2E requires an enabled tenant projection");
        assertNotNull(projection.loginPolicy(), "local E2E requires an active tenant login policy");
        assertTrue(Boolean.TRUE.equals(projection.loginPolicy().getPasswordResetEnabled()));
        assertTrue(Boolean.TRUE.equals(projection.loginPolicy().getRevokeSessionsAfterReset()));
        assertEquals("email", projection.loginPolicy().getPasswordResetMethods());
    }

    private String revocationStatus(String resetId) {
        return jdbc.queryForObject(
                "SELECT status FROM sys_public_password_reset_revocation WHERE tenant_id=? AND flow_id=?",
                String.class, TENANT, resetId);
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

    private HttpHeaders bare() {
        return browserHeaders(null, null, null);
    }

    private HttpHeaders browser(String cookie, String csrf, String ticket) {
        return browserHeaders(cookie, csrf, ticket);
    }

    private HttpHeaders browserHeaders(String cookiePair, String csrf, String ticket) {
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

    private Map<String, Object> body(String... pairs) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (int index = 0; index < pairs.length; index += 2) {
            result.put(pairs[index], pairs[index + 1]);
        }
        return result;
    }

    private String required(Map<String, Object> body, String key) {
        Object value = body == null ? null : body.get(key);
        assertTrue(value instanceof String && !((String) value).isEmpty(),
                "missing response field " + key + "; bodyKeys=" + (body == null ? "null" : body.keySet()));
        return (String) value;
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class LocalE2EAdaptersTestConfiguration {
        @Bean
        @Primary
        public PublicAccountChallengeVerifier localE2EChallengeVerifier() {
            return new PublicAccountChallengeVerifier() {
                @Override
                public PublicAccountChallengeVO issue(String tenant, String purpose, String flowId, String action) {
                    return new PublicAccountChallengeVO("{}", 120L);
                }

                @Override
                public boolean available() {
                    return true;
                }

                @Override
                public boolean verify(String tenant, String purpose, String flowId, String action,
                                      String response, String clientAddress) {
                    return CHALLENGE.equals(response);
                }
            };
        }

        /** 明文恢复渠道仅对本测试构造的合成主体可用。 */
        @Bean
        @Primary
        public PublicAccountRecoveryContact localE2ERecoveryContact(JdbcTemplate jdbc) {
            return (tenant, subjectId) -> {
                List<String> emails = jdbc.queryForList("SELECT email FROM sys_users WHERE tenant_id=? AND id=?"
                                + " AND name=? AND email_verified=1 AND status=1 AND is_delete=0",
                        String.class, tenant, subjectId, "Public Reset Local E2E");
                return emails.size() == 1 && emails.get(0).endsWith("@example-invalid.test")
                        ? Optional.of(emails.get(0)) : Optional.empty();
            };
        }

        @Bean
        @Primary
        public TenantEmailSender localE2ECapturingEmailSender() {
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
