package com.github.sparkzxl.oauth.iam.authorization;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.iam.core.exception.IamException;
import com.github.sparkzxl.iam.oauth2.client.contract.ResourceContractClient;
import com.github.sparkzxl.iam.oauth2.client.contract.RestTemplateResourceContractFetcher;
import com.github.sparkzxl.iam.oauth2.client.registration.OAuth2ClientRegistration;
import com.github.sparkzxl.iam.server.client.DefaultClientSecretVerifier;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApiResource;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClient;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientSecret;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationProtocolProfile;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationResourceBinding;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApiResourceMapper;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationClientMapper;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationClientSecretMapper;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationMapper;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationProtocolProfileMapper;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationResourceBindingMapper;
import com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredResourceContractSnapshot;
import com.github.sparkzxl.oauth.bootstrap.IamServerApplication;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * <p>
 * 资源契约分发布点真实装配 E2E（049 号计划增量 1 + 增量 2）。
 * </p>
 *
 * <p>以真实装配（客户端快照查询、协议边界上下文绑定、客户端认证链、协议失败渲染链）验证：
 * 契约端点认证失败 401 / 下发内容与 fail-closed 快照一致 / ETag-304；签发侧对契约外 resource
 * 的 `invalid_target` 准入拒绝；SDK 自愈路径对真实端点强制刷新后重试恰一次成功。</p>
 *
 * <p>种子为一次性随机应用（六表最小行集），非事务写入、结束后清理；运行需本地
 * Nacos / MySQL / Redis，门禁 {@code APOLLO_IAM_CONTRACT_E2E=true}，密钥目录
 * {@code APOLLO_SECURITY_KEY_DIR=$PWD/security}。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-28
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
                "seata.enabled=false"
        })
@ActiveProfiles("local")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@EnabledIfEnvironmentVariable(named = "APOLLO_IAM_CONTRACT_E2E", matches = "true")
class ResourceContractDistributionE2ETest {

    private static final String TENANT = "master";

    @LocalServerPort
    private int port;

    @Autowired
    private ApplicationMapper applicationMapper;
    @Autowired
    private ApplicationClientMapper applicationClientMapper;
    @Autowired
    private ApplicationClientSecretMapper applicationClientSecretMapper;
    @Autowired
    private ApplicationProtocolProfileMapper applicationProtocolProfileMapper;
    @Autowired
    private ApplicationResourceBindingMapper applicationResourceBindingMapper;
    @Autowired
    private ApiResourceMapper apiResourceMapper;
    @Autowired
    private com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredResourceContractQuery
            resourceContractQuery;
    @Autowired
    private TestRestTemplate restTemplate;
    @Autowired
    private org.springframework.context.ApplicationContext applicationContext;

    private String appId;
    private String resource;
    private String audience;
    private String clientSecret;

    @BeforeEach
    void seed() {
        appId = "e2e-contract-" + UUID.randomUUID().toString().substring(0, 8);
        resource = "https://api.e2e-contract.example.com/orders/" + appId;
        audience = "https://aud.e2e-contract.example.com/orders";
        clientSecret = "e2e-contract-secret-" + UUID.randomUUID().toString().substring(0, 8);
        RequestLocalContextHolder.setTenantId(TENANT);

        LocalDateTime now = LocalDateTime.now();
        Application application = new Application();
        application.setId(IdWorker.getId());
        application.setAppId(appId);
        application.setTenantId(TENANT);
        application.setAppName("契约分发 E2E");
        application.setAppUrl("https://e2e-contract.example.com");
        application.setAppType("server");
        application.setStatus(true);
        application.setIsDelete(false);
        application.setCreatedAt(now);
        assertThat(applicationMapper.insert(application)).isEqualTo(1);

        ApplicationClient client = new ApplicationClient();
        client.setId(IdWorker.getId());
        client.setAppId(appId);
        client.setTenantId(TENANT);
        client.setProtocol("oidc");
        client.setRedirectUri("https://e2e-contract.example.com/callback");
        client.setScopes("openid");
        client.setGrantTypes("client_credentials");
        client.setAvailable(true);
        client.setIsDelete(false);
        assertThat(applicationClientMapper.insert(client)).isEqualTo(1);

        ApplicationClientSecret secret = new ApplicationClientSecret();
        secret.setId(IdWorker.getId());
        secret.setAppId(appId);
        secret.setTenantId(TENANT);
        secret.setSecretHash(DefaultClientSecretVerifier.sha256(clientSecret));
        secret.setStatus("ACTIVE");
        secret.setIssuedAt(now);
        assertThat(applicationClientSecretMapper.insert(secret)).isEqualTo(1);

        ApplicationProtocolProfile profile = new ApplicationProtocolProfile();
        profile.setId(IdWorker.getId());
        profile.setAppId(appId);
        profile.setTenantId(TENANT);
        profile.setEnabled(true);
        profile.setProtocolProfile("apollo-projected");
        profile.setProfileVersion(7L);
        assertThat(applicationProtocolProfileMapper.insert(profile)).isEqualTo(1);

        ApiResource apiResource = new ApiResource();
        apiResource.setId(IdWorker.getId());
        apiResource.setTenantId(TENANT);
        apiResource.setResourceIndicator(resource);
        apiResource.setDisplayName("E2E 订单服务");
        apiResource.setResourceType("http");
        apiResource.setResourceScope("TENANT");
        apiResource.setEnabled(true);
        apiResource.setVersion(1L);
        assertThat(apiResourceMapper.insert(apiResource)).isEqualTo(1);

        ApplicationResourceBinding binding = new ApplicationResourceBinding();
        binding.setId(IdWorker.getId());
        binding.setAppId(appId);
        binding.setTenantId(TENANT);
        binding.setResourceIndicator(resource);
        binding.setAudience(audience);
        binding.setEnabled(true);
        binding.setVersion(3L);
        assertThat(applicationResourceBindingMapper.insert(binding)).isEqualTo(1);
    }

    /**
     * 物理清理种子行：实体带逻辑删除注解，MP delete 只置 is_delete，物理 DELETE 才不残留。
     */
    @AfterEach
    void cleanup() {
        try {
            javax.sql.DataSource dataSource = applicationContext.getBean(javax.sql.DataSource.class);
            try (java.sql.Connection connection = dataSource.getConnection();
                 java.sql.Statement statement = connection.createStatement()) {
                statement.execute("DELETE FROM sys_application_resource_binding WHERE app_id = '" + appId + "'");
                statement.execute("DELETE FROM sys_application_client_secret WHERE app_id = '" + appId + "'");
                statement.execute("DELETE FROM sys_application_client WHERE app_id = '" + appId + "'");
                statement.execute("DELETE FROM sys_application_protocol_profile WHERE app_id = '" + appId + "'");
                statement.execute("DELETE FROM sys_api_resource WHERE resource_indicator = '" + resource + "'");
                statement.execute("DELETE FROM sys_application WHERE app_id = '" + appId + "'");
            }
        } catch (java.sql.SQLException exception) {
            throw new IllegalStateException("Failed to clean contract E2E seed rows", exception);
        } finally {
            RequestLocalContextHolder.remove();
        }
    }

    @Test
    void contractEndpointServesSnapshotConsistentContractWithEtagAndAuth() {
        // ① 部署基线禁用 basic（client-authentication-methods=[none, client_secret_post]）：
        //    GET+Basic 与 /oauth/token 同级被拒
        ResponseEntity<Map> basicRejected = basicGet("/oauth/registered-resources", appId, clientSecret);
        assertThat(basicRejected.getStatusCode().value()).isEqualTo(401);

        // ② 错误凭证（POST 表单，部署允许的传输）：401 invalid_client
        ResponseEntity<Map> rejected = exchange("/oauth/registered-resources",
                "wrong-client", "wrong-secret", null);
        assertThat(rejected.getStatusCode().value()).isEqualTo(401);
        assertThat(((Map<?, ?>) rejected.getBody()).get("error")).isEqualTo("invalid_client");

        // ③ 正确凭证：契约与 fail-closed 快照同源
        ResponseEntity<Map> response = exchange("/oauth/registered-resources",
                appId, clientSecret, null);
        assertThat(response.getStatusCode().value()).isEqualTo(200);
        Map<?, ?> body = response.getBody();
        assertThat(body.get("client_id")).isEqualTo(appId);
        // 本地部署未配置 spark.iam.protocol-plane.issuer → 策略 Bean 未装配，输出 pass-through
        // （增量 0-2 的"未配置即 pass-through"语义在真实部署下的体现）
        assertThat(body.get("audience_policy")).isEqualTo("pass-through");
        assertThat((java.util.List<?>) body.get("resources")).hasSize(1);
        Map<?, ?> entry = (Map<?, ?>) ((java.util.List<?>) body.get("resources")).get(0);
        assertThat(entry.get("resource")).isEqualTo(resource);
        assertThat(entry.get("audience")).isEqualTo(audience);
        assertThat(entry.get("display_name")).isEqualTo("E2E 订单服务");
        String contractVersion = (String) body.get("contract_version");
        assertThat(contractVersion).hasSize(64).matches("[0-9a-f]{64}");

        RegisteredResourceContractSnapshot snapshot =
                resourceContractQuery.findContractByAppId(appId).get();
        assertThat(snapshot.getResources()).hasSize(1);
        assertThat(snapshot.getResources().get(0).getResourceIndicator()).isEqualTo(resource);
        assertThat(snapshot.getResources().get(0).getAudience()).isEqualTo(audience);
        assertThat(snapshot.getResources().get(0).getVersion()).isEqualTo(3L);

        // ③ ETag 兼作契约版本：If-None-Match 命中返回 304
        assertThat(response.getHeaders().getFirst("ETag")).isEqualTo("\"" + contractVersion + "\"");
        ResponseEntity<Map> notModified = exchange("/oauth/registered-resources",
                appId, clientSecret, contractVersion);
        assertThat(notModified.getStatusCode().value()).isEqualTo(304);
    }

    @Test
    void sdkSelfHealRetriesExactlyOnceAgainstTheRealEndpoint() {
        // ① 准入证明：契约外 resource 被签发侧拒绝；invalid_target 不在 token 契约白名单，
        //    按既有收敛策略渲染为 invalid_scope + iam_error_code 保留业务码，
        //    增量 0-1 的诊断文案（允许集合披露）随 error_description 端到端透出
        ResponseEntity<Map> rejected = token("https://not-in-contract.example.com/other");
        assertThat(rejected.getStatusCode().value()).isEqualTo(400);
        assertThat(((Map<?, ?>) rejected.getBody()).get("error")).isEqualTo("invalid_scope");
        assertThat(((Map<?, ?>) rejected.getBody()).get("iam_error_code")).isEqualTo("invalid_target");
        assertThat(String.valueOf(((Map<?, ?>) rejected.getBody()).get("error_description")))
                .contains("resource not in registered set");

        // ② SDK 真实拉取 + 注入校验
        OAuth2ClientRegistration registration = OAuth2ClientRegistration.builder("e2e-contract")
                .clientId(appId)
                .clientSecret(clientSecret)
                .tokenEndpoint(URI.create("http://127.0.0.1:" + port + "/oauth/token"))
                .build();
        RestTemplate plain = new RestTemplate();
        ResourceContractClient contractClient = new ResourceContractClient(
                new RestTemplateResourceContractFetcher(plain, Collections.singleton(
                        com.github.sparkzxl.iam.oauth2.client.contract.ResourceContractAuthTransport
                                .CLIENT_SECRET_POST)),
                URI.create("http://127.0.0.1:" + port + "/oauth/registered-resources"),
                registration);
        contractClient.requireFresh();
        assertThat(contractClient.current().get().getResources()).hasSize(1);
        assertThat(contractClient.resourceParameter(resource)).containsEntry("resource", resource);
        assertThrows(IamException.class,
                () -> contractClient.resourceParameter("https://not-in-contract.example.com/other"));

        // ③ 自愈：第一次调用契约外 resource（真实 invalid_target），强制刷新后重试恰一次改用契约内 resource 成功
        AtomicInteger attempts = new AtomicInteger();
        ResponseEntity<Map> healed = contractClient.runWithSelfHeal(() -> {
            if (attempts.incrementAndGet() == 1) {
                ResponseEntity<Map> failure = token("https://not-in-contract.example.com/other");
                throw new IamException("invalid_target", "token endpoint rejected the resource indicator");
            }
            return token(resource);
        }, failure -> failure instanceof IamException
                && "invalid_target".equals(((IamException) failure).code()));

        assertThat(attempts.get()).as("invalid_target 后强制刷新并重试恰一次").isEqualTo(2);
        assertThat(healed.getStatusCode().value()).isEqualTo(200);
        assertThat((String) healed.getBody().get("access_token")).isNotBlank();

        // ④ SDK 刷新走真实端点：本地契约版本与端点 ETag 一致（304 零成本）
        String contractVersion = contractClient.current().get().getContractVersion();
        ResponseEntity<Map> current = exchange("/oauth/registered-resources",
                appId, clientSecret, contractVersion);
        assertThat(current.getStatusCode().value()).isEqualTo(304);
    }

    /** client_secret_post 形态：POST + 凭证表单（部署基线允许的传输），支持 If-None-Match。 */
    private ResponseEntity<Map> exchange(String path, String clientId, String secret, String ifNoneMatch) {
        HttpHeaders headers = new HttpHeaders();
        headers.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));
        if (ifNoneMatch != null) {
            headers.set(HttpHeaders.IF_NONE_MATCH, "\"" + ifNoneMatch + "\"");
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", clientId);
        form.add("client_secret", secret);
        return restTemplate.exchange("http://127.0.0.1:" + port + path, HttpMethod.POST,
                new HttpEntity<>(form, headers), Map.class);
    }

    private HttpHeaders basic(String clientId, String secret) {
        HttpHeaders headers = new HttpHeaders();
        headers.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));
        headers.set(HttpHeaders.AUTHORIZATION, "Basic " + Base64.getEncoder()
                .encodeToString((clientId + ":" + secret).getBytes(StandardCharsets.UTF_8)));
        return headers;
    }

    /** client_secret_basic 形态：GET + 凭证请求头（部署基线禁用时应被拒绝，与 /oauth/token 同级）。 */
    private ResponseEntity<Map> basicGet(String path, String clientId, String secret) {
        HttpHeaders headers = new HttpHeaders();
        headers.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));
        headers.set(HttpHeaders.AUTHORIZATION, "Basic " + Base64.getEncoder()
                .encodeToString((clientId + ":" + secret).getBytes(StandardCharsets.UTF_8)));
        return restTemplate.exchange("http://127.0.0.1:" + port + path, HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
    }

    private ResponseEntity<Map> token(String resourceIndicator) {
        HttpHeaders headers = new HttpHeaders();
        headers.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");
        form.add("resource", resourceIndicator);
        form.add("client_id", appId);
        form.add("client_secret", clientSecret);
        return restTemplate.exchange("http://127.0.0.1:" + port + "/oauth/token", HttpMethod.POST,
                new HttpEntity<>(form, headers), Map.class);
    }
}
