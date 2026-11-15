package com.github.sparkzxl.oauth.iam.authorization;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.github.sparkzxl.iam.core.exception.IamException;
import com.github.sparkzxl.iam.oauth2.client.contract.ResourceContractClient;
import com.github.sparkzxl.iam.oauth2.client.error.OAuth2ClientException;
import com.github.sparkzxl.iam.oauth2.client.contract.ResourceContractTokenClientDecorator;
import com.github.sparkzxl.iam.oauth2.client.registration.OAuth2ClientRegistration;
import com.github.sparkzxl.iam.oauth2.client.token.OAuth2TokenClient;
import com.github.sparkzxl.iam.oauth2.client.token.OAuth2TokenRequest;
import com.github.sparkzxl.iam.server.client.DefaultClientSecretVerifier;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Base64;
import java.util.Collections;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * <p>
 * BFF 契约模式接入真实装配 E2E（049 号计划增量 2 接入演练）。
 * </p>
 *
 * <p>给 master 客户端完成检查表第①步（资源目录行 + 资源绑定 + 一条已知明文的 ACTIVE 凭证行，
 * 均为验证期新增、结束后撤回），并以 {@code spark.iam.oauth2.resource-contract.enabled=true}
 * 启动真实装配：契约模式 fail-fast 通过、令牌客户端被装饰、契约内容与绑定一致、签发侧准入
 * 对未绑定 resource 生效、装饰器注入使已绑定 resource 通过资源准入。验证完成后
 * {@code @AfterAll} 物理撤回全部种子行（含绑定），master 回到接入前状态。</p>
 *
 * <p>运行需本地 Nacos / MySQL / Redis，门禁 {@code APOLLO_IAM_CONTRACT_E2E=true}，
 * 密钥目录 {@code APOLLO_SECURITY_KEY_DIR}。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-28
 */
@SpringBootTest(
        classes = com.github.sparkzxl.oauth.bootstrap.IamServerApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT,
        properties = {
                "server.port=18701",
                "spring.cloud.nacos.discovery.enabled=false",
                "spring.cloud.service-registry.auto-registration.enabled=false",
                "dubbo.enabled=false",
                "dubbo.registry.address=N/A",
                "dubbo.metadata-report.address=N/A",
                "dubbo.protocol.port=-1",
                "dubbo.application.qos-enable=false",
                "seata.enabled=false",
                "spark-iam.oauth2.enabled=true",
                "spark-iam.oauth2.clients.master.client-id=master",
                "spark-iam.oauth2.clients.master.client-secret=" + BffContractModeE2ETest.SECRET,
                "spark-iam.oauth2.clients.master.authorization-endpoint=http://127.0.0.1:1/oauth/authorize",
                "spark-iam.oauth2.clients.master.token-endpoint=http://127.0.0.1:18701/oauth/token",
                "spark-iam.oauth2.clients.master.redirect-uri=https://localhost:3000/api/bff/callback",
                "spark-iam.oauth2.clients.master.client-authentication-method=client_secret_post",
                "spark-iam.oauth2.resource-contract.enabled=true",
                "spark-iam.oauth2.resource-contract.contracts[0].registration-id=master",
                "spark-iam.oauth2.resource-contract.contracts[0].auth-transport=post"
        })
@ActiveProfiles("local")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@EnabledIfEnvironmentVariable(named = "APOLLO_IAM_CONTRACT_E2E", matches = "true")
class BffContractModeE2ETest {

    static final String SECRET = "e2e-master-contract-secret";
    private static final String TENANT = "master";
    private static final String RESOURCE = "https://api.iam.local/bff";
    private static final String AUDIENCE = "https://api.iam.local/bff";
    private static final String DISPLAY_NAME = "BFF 管理台 API（契约接入验证）";
    private static final String JDBC_URL = "jdbc:mysql://127.0.0.1:3306/apollo_dev_iam";

    @LocalServerPort
    private int port;

    @Autowired
    private OAuth2TokenClient tokenClient;
    @Autowired
    private com.github.sparkzxl.iam.oauth2.client.contract.ResourceContractClientRegistry
            contractRegistry;
    @Autowired
    private TestRestTemplate restTemplate;

    /** 种子期改动的凭证行 id：撤回时按 id 精确恢复，不触碰轮换期本就处于 RETIRING 的无关行。 */
    private static final java.util.List<Long> flippedSecretIds = new java.util.ArrayList<>();
    /** 种子前的 master grant_types 原值：撤回时精确恢复。 */
    private static String originalGrantTypes;

    @BeforeAll
    static void seedMasterBinding() throws Exception {
        // 检查表第①步：master 的 protocol profile 行已存在（enabled / apollo-projected），
        // 这里补齐验证所需的资源目录行、资源绑定与一条已知明文的 ACTIVE 凭证行
        try (Connection connection = DriverManager.getConnection(JDBC_URL, "root", "123456");
             Statement statement = connection.createStatement()) {
            long resourceId = IdWorker.getId();
            long bindingId = IdWorker.getId();
            long secretId = IdWorker.getId();
            statement.execute("DELETE FROM sys_application_resource_binding WHERE app_id='master'"
                    + " AND resource_indicator='" + RESOURCE + "'");
            statement.execute("DELETE FROM sys_api_resource WHERE resource_indicator='" + RESOURCE + "'");
            statement.execute("DELETE FROM sys_application_client_secret WHERE app_id='master'"
                    + " AND secret_hint='contract-e2e'");
            // 快照原值（按 id/值精确恢复，避免误动轮换期本就 RETIRING 的无关凭证行）
            try (ResultSet rs = statement.executeQuery(
                    "SELECT id FROM sys_application_client_secret"
                    + " WHERE app_id='master' AND status='ACTIVE'")) {
                while (rs.next()) {
                    flippedSecretIds.add(rs.getLong(1));
                }
            }
            try (ResultSet rs = statement.executeQuery(
                    "SELECT grant_types FROM sys_application_client WHERE app_id='master'")) {
                if (rs.next()) {
                    originalGrantTypes = rs.getString(1);
                }
            }
            // uk_app_active_secret 限制每 app 仅一条 ACTIVE：原条临时转 RETIRING（仍在可用集合，
            // 契约拉取窗口内 master 原凭证不失效），撤回时按 id 恢复
            for (Long id : flippedSecretIds) {
                statement.execute("UPDATE sys_application_client_secret SET status='RETIRING'"
                        + " WHERE id=" + id);
            }
            // 验证期临时补充 client_credentials grant：准入探针与注入签发需要（撤回时恢复原值）
            statement.execute("UPDATE sys_application_client SET grant_types="
                    + "'authorization_code refresh_token client_credentials' WHERE app_id='master'");
            statement.execute("INSERT INTO sys_api_resource (id, tenant_id, resource_indicator,"
                    + " display_name, resource_type, resource_scope, enabled, version, created_at)"
                    + " VALUES ('" + resourceId + "', '" + TENANT + "', '" + RESOURCE + "', '" + DISPLAY_NAME
                    + "', 'http', 'TENANT', 1, 1, NOW())");
            statement.execute("INSERT INTO sys_application_resource_binding (id, tenant_id, app_id,"
                    + " resource_indicator, audience, enabled, version, created_at)"
                    + " VALUES ('" + bindingId + "', '" + TENANT + "', 'master', '" + RESOURCE + "', '"
                    + AUDIENCE + "', 1, 1, NOW())");
            statement.execute("INSERT INTO sys_application_client_secret (id, tenant_id, app_id,"
                    + " secret_hash, secret_hint, status, issued_at, created_at)"
                    + " VALUES ('" + secretId + "', '" + TENANT + "', 'master', '"
                    + DefaultClientSecretVerifier.sha256(SECRET) + "', 'contract-e2e', 'ACTIVE', NOW(), NOW())");
        }
    }

    @AfterAll
    static void withdrawMasterBinding() throws Exception {
        // 检查表要求：验证完成后撤回绑定与全部验证期种子行，master 回到接入前状态
        // （凭证与 grant_types 按种子期快照精确恢复，不用状态值盲扫）
        try (Connection connection = DriverManager.getConnection(JDBC_URL, "root", "123456");
             Statement statement = connection.createStatement()) {
            statement.execute("DELETE FROM sys_application_resource_binding WHERE app_id='master'"
                    + " AND resource_indicator='" + RESOURCE + "'");
            statement.execute("DELETE FROM sys_api_resource WHERE resource_indicator='" + RESOURCE + "'");
            statement.execute("DELETE FROM sys_application_client_secret WHERE app_id='master'"
                    + " AND secret_hint='contract-e2e'");
            for (Long id : flippedSecretIds) {
                statement.execute("UPDATE sys_application_client_secret SET status='ACTIVE'"
                        + " WHERE id=" + id);
            }
            if (originalGrantTypes != null) {
                statement.execute("UPDATE sys_application_client SET grant_types='"
                        + originalGrantTypes.replace("'", "''") + "' WHERE app_id='master'");
            }
        }
    }

    @Test
    void contractModeFailsFastWithMasterBindingAndDecoratesTheTokenClient() {
        // ① 真实装配：契约模式开启后令牌客户端被装饰，契约经 fail-fast 装载（context 已启动即证明）
        assertThat(tokenClient).isInstanceOf(ResourceContractTokenClientDecorator.class);
        assertThat(contractRegistry.forClient("master").get().soleResourceParameter()).containsEntry("resource", RESOURCE);

        // ② 契约内容与绑定同源（resource/audience/display_name 来自目录与绑定行）
        com.github.sparkzxl.iam.oauth2.client.contract.ResourceContract contract =
                contractRegistry.forClient("master").get().current().get();
        assertThat(contract.getClientId()).isEqualTo("master");
        assertThat(contract.getAudiencePolicy()).isEqualTo("pass-through");
        assertThat(contract.getResources()).hasSize(1);
        assertThat(contract.getResources().get(0).getResource()).isEqualTo(RESOURCE);
        assertThat(contract.getResources().get(0).getAudience()).isEqualTo(AUDIENCE);
        assertThat(contract.getResources().get(0).getDisplayName()).isEqualTo(DISPLAY_NAME);

        // ③ 端点同源：契约版本与端点 ETag 一致（POST 表单，部署允许的传输）
        assertThat(exchange("/oauth/registered-resources", contract.getContractVersion())
                .getStatusCode().value()).isEqualTo(304);
    }

    @Test
    void issuanceAdmissionAndDecoratorInjectionAreLiveForMaster() {
        // ① 准入证明：未绑定 resource 的 client_credentials 被签发侧拒绝
        //   （invalid_target 不在 token 契约白名单，按既有收敛策略渲染为 invalid_scope + 业务码保留）
        ResponseEntity<Map> rejected = credentialsProbe("https://not-bound.example.com/other");
        assertThat(rejected.getStatusCode().value()).isEqualTo(400);
        assertThat(((Map<?, ?>) rejected.getBody()).get("error")).isEqualTo("invalid_scope");
        assertThat(((Map<?, ?>) rejected.getBody()).get("iam_error_code")).isEqualTo("invalid_target");

        // ② 装饰器注入真实签发：autowire 的令牌客户端（装饰器）自动注入已绑定 resource，
        //    client_credentials 真实签发成功，且 access_token 的 aud 即该资源
        OAuth2ClientRegistration registration = OAuth2ClientRegistration.builder("master")
                .clientId("master")
                .clientSecret(SECRET)
                .clientAuthenticationMethod("client_secret_post")
                .authorizationEndpoint(URI.create("http://127.0.0.1:18701/oauth/authorize"))
                .tokenEndpoint(URI.create("http://127.0.0.1:18701/oauth/token"))
                .build();
        com.github.sparkzxl.iam.oauth2.client.token.OAuth2TokenResponse response = tokenClient.exchange(
                OAuth2TokenRequest.clientCredentials(registration).build());
        assertThat(response.accessToken()).isNotBlank();

        String[] jwtParts = response.accessToken().split("\\.");
        assertThat(jwtParts.length).isEqualTo(3);
        String payload = new String(java.util.Base64.getUrlDecoder().decode(jwtParts[1]),
                StandardCharsets.UTF_8);
        assertThat(com.github.sparkzxl.iam.core.util.JsonUtils.parseMap(payload).get("aud"))
                .isEqualTo(RESOURCE);
    }

    /** client_secret_post 形态：POST + 凭证表单（部署基线允许的传输），支持 If-None-Match。 */
    private ResponseEntity<Map> exchange(String path, String ifNoneMatch) {
        HttpHeaders headers = new HttpHeaders();
        headers.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));
        if (ifNoneMatch != null) {
            headers.set(HttpHeaders.IF_NONE_MATCH, "\"" + ifNoneMatch + "\"");
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", "master");
        form.add("client_secret", SECRET);
        return restTemplate.exchange("http://127.0.0.1:" + port + path, HttpMethod.POST,
                new HttpEntity<>(form, headers), Map.class);
    }

    /** client_credentials 准入探针：resource 校验先于签发，可直接区分准入拒绝与签发成功。 */
    private ResponseEntity<Map> credentialsProbe(String resourceIndicator) {
        HttpHeaders headers = new HttpHeaders();
        headers.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");
        form.add("resource", resourceIndicator);
        form.add("client_id", "master");
        form.add("client_secret", SECRET);
        return restTemplate.exchange("http://127.0.0.1:" + port + "/oauth/token", HttpMethod.POST,
                new HttpEntity<>(form, headers), Map.class);
    }

    private ResponseEntity<Map> token(String resourceIndicator) {
        HttpHeaders headers = new HttpHeaders();
        headers.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "refresh_token");
        form.add("refresh_token", "fake-refresh-token");
        form.add("resource", resourceIndicator);
        form.add("client_id", "master");
        form.add("client_secret", SECRET);
        return restTemplate.exchange("http://127.0.0.1:" + port + "/oauth/token", HttpMethod.POST,
                new HttpEntity<>(form, headers), Map.class);
    }
}
