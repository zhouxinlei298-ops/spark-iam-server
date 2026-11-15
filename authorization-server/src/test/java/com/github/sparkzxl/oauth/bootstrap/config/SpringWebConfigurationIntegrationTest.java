package com.github.sparkzxl.oauth.bootstrap.config;

import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.iam.core.context.OauthContextManager;
import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.server.token.AccessToken;
import com.github.sparkzxl.iam.server.token.Authorization;
import com.github.sparkzxl.iam.server.token.AuthorizationService;
import com.github.sparkzxl.iam.server.token.AuthorizationTokenType;
import com.github.sparkzxl.web.config.DefaultWebConfig;
import com.github.sparkzxl.web.interceptor.HttpRequestInterceptor;
import com.github.sparkzxl.web.interceptor.InnerInterceptorFactory;
import java.time.Instant;
import java.util.Collections;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.IamAdminBearerInterceptor;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.TenantContextTrustInterceptor;
import com.github.sparkzxl.oauth.iam.shared.context.ApolloOauthContextBinder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup;

/**
 * SpringWeb配置Integration测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(SpringExtension.class)
@WebAppConfiguration
@ContextConfiguration(classes = SpringWebConfigurationIntegrationTest.WebConfiguration.class)
@TestPropertySource(properties = {
        "spark-iam.enabled=true",
        "spring.web.interceptor-config-list[0].name=preAuth",
        "spark-iam.admin-boundary.console-resource=https://oauth.example.test/admin"
})
class SpringWebConfigurationIntegrationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;
    @Autowired
    private AuthorizationService authorizationService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = webAppContextSetup(webApplicationContext).build();
        webApplicationContext.getBean(IamAdminBearerInterceptor.class);
    }

    @AfterEach
    void tearDown() {
        RequestLocalContextHolder.remove();
        reset(authorizationService);
    }

    @Test
    void enabledFlagRegistersBearerBoundaryAndRejectsMissingToken() throws Exception {
        mockMvc.perform(get("/admin/probe"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(authorizationService);
    }

    @Test
    void generatedAssetCrudRouteIsBlockedBeforeAdminAuthentication() throws Exception {
        mockMvc.perform(get("/admin/platform/tenant-auth-page-asset/page"))
                .andExpect(status().isNotFound());

        verifyNoInteractions(authorizationService);
    }

    @Test
    void legacyTokenWithoutConsoleResourceIsRejectedAfterA01() throws Exception {
        // A-01 反转（U6）：任意 active 人令牌不再放行——无 authorized_resource 的旧令牌 403
        when(authorizationService.findByToken("signed-token", AuthorizationTokenType.ACCESS_TOKEN))
                .thenReturn(Optional.of(authorization("app-a")));

        mockMvc.perform(get("/admin/probe").header("Authorization", "Bearer signed-token"))
                .andExpect(status().isForbidden());

        verify(authorizationService, times(1)).findByToken("signed-token", AuthorizationTokenType.ACCESS_TOKEN);
    }

    @Test
    void masterUserWithConsoleResourceAndWriteScopeIsAllowed() throws Exception {
        when(authorizationService.findByToken("master-token", AuthorizationTokenType.ACCESS_TOKEN))
                .thenReturn(Optional.of(authorization("master", "https://oauth.example.test/admin",
                        "master", scopes("iam.admin.read", "iam.admin.write"))));

        mockMvc.perform(get("/admin/probe").header("Authorization", "Bearer master-token"))
                .andExpect(status().isOk())
                .andExpect(content().string("42"));

        verify(authorizationService, times(1)).findByToken("master-token", AuthorizationTokenType.ACCESS_TOKEN);
    }

    @Test
    void systemUserTypeInsideMasterTenantIsRejected() throws Exception {
        // D2 裁决：userType 允许集仅 master，master 租户内 system 用户同样 403
        when(authorizationService.findByToken("system-token", AuthorizationTokenType.ACCESS_TOKEN))
                .thenReturn(Optional.of(authorization("master", "https://oauth.example.test/admin",
                        "master", scopes("iam.admin.write"), "system")));

        mockMvc.perform(get("/admin/probe").header("Authorization", "Bearer system-token"))
                .andExpect(status().isForbidden());
    }

    @Test
    void consoleReadScopeAllowsQueryActionButRejectsWriteAction() throws Exception {
        when(authorizationService.findByToken("read-token", AuthorizationTokenType.ACCESS_TOKEN))
                .thenReturn(Optional.of(authorization("master", "https://oauth.example.test/admin",
                        "master", scopes("iam.admin.read"))));

        mockMvc.perform(post("/admin/user/page").header("Authorization", "Bearer read-token"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/admin/user/save").header("Authorization", "Bearer read-token")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void platformPathRequiresPlatformScopeAndMasterTenant() throws Exception {
        // 缺 platform scope
        when(authorizationService.findByToken("plat-read-only", AuthorizationTokenType.ACCESS_TOKEN))
                .thenReturn(Optional.of(authorization("master", "https://oauth.example.test/admin",
                        "master", scopes("iam.admin.read", "iam.admin.write"))));
        mockMvc.perform(get("/admin/platform/signing-keys").header("Authorization", "Bearer plat-read-only"))
                .andExpect(status().isForbidden());

        // 有 platform scope 且身份租户=master（管理员租户），工作租户切到非 master 仍允许（管理所有租户）
        when(authorizationService.findByToken("plat-ok-token", AuthorizationTokenType.ACCESS_TOKEN))
                .thenReturn(Optional.of(authorization("master", "https://oauth.example.test/admin",
                        "master", scopes("iam.admin.read", "iam.admin.write", "iam.admin.platform"))));
        String timestamp = String.valueOf(System.currentTimeMillis());
        mockMvc.perform(get("/admin/platform/signing-keys")
                        .header("Authorization", "Bearer plat-ok-token")
                        .header("tenantId", "tenant-b")
                        .header(com.github.sparkzxl.oauth.sharedkernel.security.TenantContextSignature.SOURCE_HEADER,
                                com.github.sparkzxl.oauth.sharedkernel.security.TenantContextSignature.APOLLO_USER_WEB_ADMIN_SOURCE)
                        .header(com.github.sparkzxl.oauth.sharedkernel.security.TenantContextSignature.TIMESTAMP_HEADER, timestamp)
                        .header(com.github.sparkzxl.oauth.sharedkernel.security.TenantContextSignature.SIGNATURE_HEADER,
                                com.github.sparkzxl.oauth.keyringtest.KeyringTestSupport.bff("web-boundary-test").sign(
                                        com.github.sparkzxl.oauth.sharedkernel.security.TenantContextSignature.APOLLO_USER_WEB_ADMIN_SOURCE,
                                        "tenant-b", timestamp, "plat-ok-token")))
                .andExpect(status().isOk());

        // 身份租户非 master（即使 userType=master）→ 平台路径 403
        when(authorizationService.findByToken("plat-tenant-b-token", AuthorizationTokenType.ACCESS_TOKEN))
                .thenReturn(Optional.of(authorization("master", "https://oauth.example.test/admin",
                        "tenant-b", scopes("iam.admin.read", "iam.admin.write", "iam.admin.platform"))));
        mockMvc.perform(get("/admin/platform/signing-keys")
                        .header("Authorization", "Bearer plat-tenant-b-token"))
                .andExpect(status().isForbidden());
    }

    @Test
    void clientWithoutResourceIsRejectedEvenWhenOtherClaimsAreValid() throws Exception {
        // 无迁移例外：master 用户 + 正确 scopes，但 token 无 authorized_resource → 403
        when(authorizationService.findByToken("no-resource-token", AuthorizationTokenType.ACCESS_TOKEN))
                .thenReturn(Optional.of(authorization("master", null, "master",
                        scopes("iam.admin.read", "iam.admin.write", "iam.admin.platform"))));

        mockMvc.perform(get("/admin/probe").header("Authorization", "Bearer no-resource-token"))
                .andExpect(status().isForbidden());
    }

    @Test
    void legacyBarePrefixesRequireBearerBeforeAnyProcessing() throws Exception {
        // A-02（2026-11-05）：三个历史裸前缀并入 admin Bearer 边界，无凭证一律 403
        mockMvc.perform(get("/password-security/list"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/user-role-relation/page"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/social-provider-secret-audit/page"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(authorizationService);
    }

    @Test
    void openApiSmsEndpointIsRetiredAfterHardRemoval() throws Exception {
        // A-02：/openapi/sms Controller 已删除（前端 sendVerificationCode 为死代码）
        mockMvc.perform(get("/openapi/sms/sendVerificationCode"))
                .andExpect(status().isNotFound());

        verifyNoInteractions(authorizationService);
    }

    private Authorization authorization(String clientId) {
        return new Authorization("auth-id", "family-id", clientId, "42",
                identity("master", Collections.emptyMap()),
                OAuth2Grant.AUTHORIZATION_CODE, Collections.emptySet(),
                new AccessToken("signed-token", Instant.now().minusSeconds(30), Instant.now().plusSeconds(60), false),
                null, Instant.now(), Collections.emptyMap(), null, 0L, null);
    }

    private Authorization authorization(String clientId, String resource, String tenantId,
                                       java.util.Set<String> scopes) {
        return authorization(clientId, resource, tenantId, scopes, "master");
    }

    private Authorization authorization(String clientId, String resource, String tenantId,
                                       java.util.Set<String> scopes, String userType) {
        java.util.Map<String, Object> attributes = new java.util.HashMap<>();
        if (resource != null) {
            attributes.put(com.github.sparkzxl.iam.server.token.storage.AuthorizationStorageProjection.AUTHORIZED_RESOURCE,
                    resource);
        }
        java.util.Map<String, Object> claims = new java.util.HashMap<>();
        claims.put("userType", userType);
        return new Authorization("auth-id", "family-id", clientId, "42", identity(tenantId, claims),
                OAuth2Grant.AUTHORIZATION_CODE, scopes,
                new AccessToken("signed-token", Instant.now().minusSeconds(30), Instant.now().plusSeconds(60), false),
                null, Instant.now(), attributes, null, 0L, null);
    }

    private IdentityPrincipal identity(String tenantId) {
        return new IdentityPrincipal("42", "alice", "Alice", "alice@example.test", tenantId,
                Collections.emptyMap());
    }

    private AuthenticatedIdentity identity(String tenantId, java.util.Map<String, Object> claims) {
        return new AuthenticatedIdentity(identity(tenantId), Collections.emptySet(), Instant.now(), claims);
    }

    private java.util.Set<String> scopes(String... values) {
        return new java.util.HashSet<>(java.util.Arrays.asList(values));
    }

    @Test
    void enabledFlagDoesNotApplyAdminBoundaryToNonAdminPath() throws Exception {
        mockMvc.perform(get("/health/probe"))
                .andExpect(status().isOk())
                .andExpect(content().string("public"));

        verifyNoInteractions(authorizationService);
    }

    @Test
    void enabledFlagIgnoresLegacyRemoteInnerInterceptorEntries() {
        InnerInterceptorFactory factory = webApplicationContext.getBean(InnerInterceptorFactory.class);
        HttpRequestInterceptor interceptor = webApplicationContext.getBean(HttpRequestInterceptor.class);

        assertEquals(1, factory.getInterceptors().size());
        assertEquals(1, interceptor.getInnerInterceptorList().size());
        assertEquals("context", interceptor.getInnerInterceptorList().get(0).named());
    }

    /**
     * Web配置。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    @Configuration
    @EnableWebMvc
    @Import({DefaultWebConfig.class, SparkIamWebConfiguration.class, SpringWebConfiguration.class,
            IamAdminBearerInterceptor.class, TenantContextTrustInterceptor.class})
    static class WebConfiguration {

        @Bean
        AuthorizationService authorizationService() {
            return mock(AuthorizationService.class);
        }

        @Bean
        com.github.sparkzxl.security.keyring.api.BffTenantContextSigner bffTenantContextSigner() {
            return com.github.sparkzxl.oauth.keyringtest.KeyringTestSupport.bff("web-boundary-test");
        }

        @Bean
        OauthContextManager oauthContextManager() {
            return new OauthContextManager(new ApolloOauthContextBinder());
        }

        @Bean
        ProbeController probeController() {
            return new ProbeController();
        }

    }

    /**
     * Probe控制器。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    @RestController
    static class ProbeController {

        @GetMapping("/admin/probe")
        String adminProbe() {
            return RequestLocalContextHolder.getUserId(String.class);
        }

        // A-01 矩阵探针：以真实管理面动作形态（POST /page 查询、POST /save 写、GET 平台读）挂拦截器
        @org.springframework.web.bind.annotation.PostMapping("/admin/user/page")
        String userPageProbe() {
            return RequestLocalContextHolder.getUserId(String.class);
        }

        @org.springframework.web.bind.annotation.PostMapping("/admin/user/save")
        String userSaveProbe() {
            return RequestLocalContextHolder.getUserId(String.class);
        }

        @org.springframework.web.bind.annotation.GetMapping("/admin/platform/signing-keys")
        String platformProbe() {
            return RequestLocalContextHolder.getUserId(String.class);
        }

        @GetMapping("/health/probe")
        String healthProbe() {
            return "public";
        }

        // A-02：裸前缀在真实部署由既有 Controller 承载；这里提供同前缀桩，
        // 让 MockMvc 有 handler 可挂拦截器（无 handler 时拦截器不执行、直接 404）。
        @GetMapping("/password-security/list")
        String passwordSecurityProbe() {
            return "password-security";
        }

        @GetMapping("/user-role-relation/page")
        String userRoleRelationProbe() {
            return "user-role-relation";
        }

        @GetMapping("/social-provider-secret-audit/page")
        String socialProviderSecretAuditProbe() {
            return "social-provider-secret-audit";
        }
    }
}
