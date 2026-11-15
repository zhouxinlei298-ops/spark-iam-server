package com.github.sparkzxl.oauth.bootstrap.config;

import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.iam.core.audit.IamAuditEventPublisher;
import com.github.sparkzxl.iam.core.context.OauthContextManager;
import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.server.token.AccessToken;
import com.github.sparkzxl.iam.server.token.Authorization;
import com.github.sparkzxl.iam.server.token.AuthorizationService;
import com.github.sparkzxl.iam.server.token.AuthorizationTokenType;
import com.github.sparkzxl.iam.server.token.storage.AuthorizationStorageProjection;
import com.github.sparkzxl.web.config.DefaultWebConfig;
import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.IamSdkBearerInterceptor;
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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup;

/**
 * SDK 面 Bearer 边界集成测试（经 {@code SpringWebConfiguration} 注册的完整拦截链）。
 *
 * <p>覆盖 U1 门禁：无 Bearer 401/403、普通用户（sdk resource + read scope）200、
 * console resource 403、写路径要求 write scope、{@code tenantId} 头被忽略、
 * 旧路径 {@code /admin/api/v1/**} 已无处理器（404）。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
@ExtendWith(SpringExtension.class)
@WebAppConfiguration
@ContextConfiguration(classes = IamSdkBearerBoundaryIntegrationTest.WebConfiguration.class)
@TestPropertySource(properties = {
        "spark-iam.enabled=true",
        "spring.web.interceptor-config-list[0].name=preAuth",
        "spark-iam.sdk.resource=https://oauth.example.test/internal/api/v1"
})
class IamSdkBearerBoundaryIntegrationTest {

    private static final String TOKEN = "sdk-token";
    private static final String SDK_RESOURCE = "https://oauth.example.test/internal/api/v1";
    private static final String CONSOLE_RESOURCE = "https://oauth.example.test/admin";

    @Autowired
    private WebApplicationContext webApplicationContext;
    @Autowired
    private AuthorizationService authorizationService;

    private MockMvc mockMvc;

    /**
     * setUp。
     */
    @BeforeEach
    void setUp() {
        mockMvc = webAppContextSetup(webApplicationContext).build();
    }

    /**
     * tearDown。
     */
    @AfterEach
    void tearDown() {
        RequestLocalContextHolder.remove();
        reset(authorizationService);
    }

    @Test
    void missingBearerIsRejectedWithoutTokenLookup() throws Exception {
        mockMvc.perform(get("/internal/api/v1/probe"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(authorizationService);
    }

    @Test
    void legacyAdminApiPathHasNoHandlerAfterHardCut() throws Exception {
        mockMvc.perform(post("/admin/api/v1/users:page"))
                .andExpect(status().isNotFound());

        verifyNoInteractions(authorizationService);
    }

    @Test
    void normalUserTokenWithSdkResourceIsAllowedAndTenantHeaderIgnored() throws Exception {
        stubToken(authorization(OAuth2Grant.AUTHORIZATION_CODE, "iam.admin.read", SDK_RESOURCE));

        mockMvc.perform(get("/internal/api/v1/probe")
                        .header("Authorization", "Bearer " + TOKEN)
                        .header("tenantId", "victim-tenant"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
                .andExpect(content().string("tenant-a|42"));
    }

    @Test
    void consoleResourceIsRejected() throws Exception {
        stubToken(authorization(OAuth2Grant.AUTHORIZATION_CODE, "iam.admin.read", CONSOLE_RESOURCE));

        mockMvc.perform(get("/internal/api/v1/probe").header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isForbidden());
    }

    @Test
    void clientCredentialsTokenIsRejected() throws Exception {
        stubToken(authorization(OAuth2Grant.CLIENT_CREDENTIALS, "iam.admin.read", SDK_RESOURCE));

        mockMvc.perform(get("/internal/api/v1/probe").header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isForbidden());
    }

    @Test
    void writePathRequiresWriteScope() throws Exception {
        stubToken(authorization(OAuth2Grant.AUTHORIZATION_CODE, "iam.admin.read", SDK_RESOURCE));

        mockMvc.perform(post("/internal/api/v1/users")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void queryActionPostRequiresOnlyReadScope() throws Exception {
        stubToken(authorization(OAuth2Grant.AUTHORIZATION_CODE, "iam.admin.read", SDK_RESOURCE));

        mockMvc.perform(post("/internal/api/v1/users:page")
                        .header("Authorization", "Bearer " + TOKEN)
                        .header("tenantId", "victim-tenant")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(content().string("tenant-a|42"));
    }

    private void stubToken(Authorization authorization) {
        when(authorizationService.findByToken(TOKEN, AuthorizationTokenType.ACCESS_TOKEN))
                .thenReturn(Optional.of(authorization));
    }

    private Authorization authorization(OAuth2Grant grantType, String scope, String resource) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("userType", "system");
        AuthenticatedIdentity identity = new AuthenticatedIdentity(
                new IdentityPrincipal("42", "alice", "Alice", "alice@example.test", "tenant-a",
                        Collections.emptyMap()),
                Collections.emptySet(), Instant.now(), claims);
        Map<String, Object> attributes = new HashMap<>();
        attributes.put(AuthorizationStorageProjection.AUTHORIZED_RESOURCE, resource);
        return new Authorization("auth-id", "family-id", "sdk-client", "42", identity,
                grantType, new HashSet<>(Collections.singletonList(scope)),
                new AccessToken(TOKEN, Instant.now().minusSeconds(30), Instant.now().plusSeconds(60), false),
                null, Instant.now(), attributes, null, 0L, null, null);
    }

    /**
     * Web配置。
     *
     * @author zhouxinlei
     * @since 2026-11-05
     */
    @Configuration
    @EnableWebMvc
    @Import({DefaultWebConfig.class, SparkIamWebConfiguration.class, SpringWebConfiguration.class,
            IamSdkBearerInterceptor.class})
    static class WebConfiguration {

        @Bean
        AuthorizationService authorizationService() {
            return mock(AuthorizationService.class);
        }

        @Bean
        IamAuditEventPublisher auditEventPublisher() {
            return mock(IamAuditEventPublisher.class);
        }

        @Bean
        OauthContextManager oauthContextManager() {
            return new OauthContextManager(new ApolloOauthContextBinder());
        }

        @Bean
        SdkProbeController sdkProbeController() {
            return new SdkProbeController();
        }

    }

    /**
     * SDK面Probe控制器。
     *
     * @author zhouxinlei
     * @since 2026-11-05
     */
    @RestController
    static class SdkProbeController {

        @GetMapping("/internal/api/v1/probe")
        String probe() {
            return contextSnapshot();
        }

        @PostMapping("/internal/api/v1/users:page")
        String pageUsers() {
            return contextSnapshot();
        }

        @PostMapping("/internal/api/v1/users")
        String saveUser() {
            return contextSnapshot();
        }

        private String contextSnapshot() {
            return RequestLocalContextHolder.getTenantId() + "|"
                    + RequestLocalContextHolder.getUserId(String.class);
        }
    }
}
