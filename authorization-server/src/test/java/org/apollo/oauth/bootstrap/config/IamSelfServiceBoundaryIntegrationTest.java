package org.apollo.oauth.bootstrap.config;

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
import com.github.sparkzxl.web.config.DefaultWebConfig;
import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.apollo.oauth.administration.shared.infrastructure.security.IamAdminBearerInterceptor;
import org.apollo.oauth.administration.shared.infrastructure.security.IamSelfServiceInterceptor;
import org.apollo.oauth.iam.shared.context.ApolloOauthContextBinder;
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
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup;

/**
 * 自服务面 Bearer 边界集成测试（经 {@code SpringWebConfiguration} 注册的完整拦截链）。
 *
 * <p>覆盖 U3 门禁：普通用户（任意 userType、非 master client）访问 {@code /me/**} 200、
 * {@code tenantId} 头忽略、无 Bearer 403、client_credentials 403；旧别名
 * {@code /admin/personal/**} 过渡期继续走 admin 边界（无凭证 403、client_credentials 403）；
 * {@code /admin/**} console 面不受影响（普通用户放行属现状，A-01 在 U6 才收紧）。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
@ExtendWith(SpringExtension.class)
@WebAppConfiguration
@ContextConfiguration(classes = IamSelfServiceBoundaryIntegrationTest.WebConfiguration.class)
@TestPropertySource(properties = {
        "spark-iam.enabled=true",
        "spring.web.interceptor-config-list[0].name=preAuth"
})
class IamSelfServiceBoundaryIntegrationTest {

    private static final String TOKEN = "self-token";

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
    void normalUserTokenReachesSelfServiceWithIdentityTenant() throws Exception {
        stubToken(authorization(OAuth2Grant.AUTHORIZATION_CODE, "app-a"));

        mockMvc.perform(get("/me/info")
                        .header("Authorization", "Bearer " + TOKEN)
                        .header("tenantId", "victim-tenant"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
                .andExpect(content().string("tenant-a|42"));
    }

    @Test
    void missingBearerOnSelfServiceIsRejectedWithoutTokenLookup() throws Exception {
        mockMvc.perform(get("/me/info"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(authorizationService);
    }

    @Test
    void clientCredentialsTokenOnSelfServiceIsRejected() throws Exception {
        stubToken(authorization(OAuth2Grant.CLIENT_CREDENTIALS, "app-a"));

        mockMvc.perform(get("/me/info").header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isForbidden());
    }

    @Test
    void selfServiceRoutesBindIdentityTenantWithoutAdminSignature() throws Exception {
        // 非 master client 的人令牌（现状 console 面也放行，见 A-01/U6）在 /me 上拿到的是身份租户，
        // 而不是任何可切的工作租户；这锁定 /me 与 console 面「签名 BFF 头切租户」语义分离。
        stubToken(authorization(OAuth2Grant.AUTHORIZATION_CODE, "app-a"));

        mockMvc.perform(get("/me/passkeys")
                        .header("Authorization", "Bearer " + TOKEN)
                        .header("tenantId", "master"))
                .andExpect(status().isOk())
                .andExpect(content().string("tenant-a|42"));
    }

    @Test
    void legacyPersonalAliasStillGoesThroughAdminBoundary() throws Exception {
        mockMvc.perform(get("/admin/personal/info"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(authorizationService);
    }

    @Test
    void clientCredentialsTokenOnAdminProbeIsRejected() throws Exception {
        stubToken(authorization(OAuth2Grant.CLIENT_CREDENTIALS, "app-a"));

        mockMvc.perform(get("/admin/probe").header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isForbidden());
    }

    private void stubToken(Authorization authorization) {
        when(authorizationService.findByToken(TOKEN, AuthorizationTokenType.ACCESS_TOKEN))
                .thenReturn(Optional.of(authorization));
    }

    private Authorization authorization(OAuth2Grant grantType, String clientId) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("userType", "system");
        AuthenticatedIdentity identity = new AuthenticatedIdentity(
                new IdentityPrincipal("42", "alice", "Alice", "alice@example.test", "tenant-a",
                        Collections.emptyMap()),
                Collections.emptySet(), Instant.now(), claims);
        return new Authorization("auth-id", "family-id", clientId, "42", identity,
                grantType, Collections.emptySet(),
                new AccessToken(TOKEN, Instant.now().minusSeconds(30), Instant.now().plusSeconds(60), false),
                null, Instant.now(), Collections.emptyMap(), null, 0L, null, null);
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
            IamAdminBearerInterceptor.class, IamSelfServiceInterceptor.class})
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
        org.apollo.security.keyring.api.BffTenantContextSigner bffTenantContextSigner() {
            return org.apollo.oauth.keyringtest.KeyringTestSupport.bff("self-service-boundary-test");
        }

        @Bean
        OauthContextManager oauthContextManager() {
            return new OauthContextManager(new ApolloOauthContextBinder());
        }

        @Bean
        SelfServiceProbeController selfServiceProbeController() {
            return new SelfServiceProbeController();
        }

        @Bean
        LegacyPersonalProbeController legacyPersonalProbeController() {
            return new LegacyPersonalProbeController();
        }

        @Bean
        AdminProbeController adminProbeController() {
            return new AdminProbeController();
        }

    }

    /**
     * 自服务面Probe控制器。
     *
     * @author zhouxinlei
     * @since 2026-11-05
     */
    @org.springframework.web.bind.annotation.RestController
    @org.springframework.web.bind.annotation.RequestMapping("/me")
    static class SelfServiceProbeController {

        @GetMapping("/info")
        String info() {
            return contextSnapshot();
        }

        @GetMapping("/passkeys")
        String passkeys() {
            return contextSnapshot();
        }

        private String contextSnapshot() {
            return RequestLocalContextHolder.getTenantId() + "|"
                    + RequestLocalContextHolder.getUserId(String.class);
        }
    }

    /**
     * 旧自服务别名Probe控制器（过渡期仍走 admin 边界）。
     *
     * @author zhouxinlei
     * @since 2026-11-05
     */
    @org.springframework.web.bind.annotation.RestController
    @org.springframework.web.bind.annotation.RequestMapping("/admin/personal")
    static class LegacyPersonalProbeController {

        @GetMapping("/info")
        String info() {
            return contextSnapshot();
        }

        private String contextSnapshot() {
            return RequestLocalContextHolder.getTenantId() + "|"
                    + RequestLocalContextHolder.getUserId(String.class);
        }
    }

    /**
     * 管理面Probe控制器。
     *
     * @author zhouxinlei
     * @since 2026-11-05
     */
    @org.springframework.web.bind.annotation.RestController
    static class AdminProbeController {

        @GetMapping("/admin/probe")
        String adminProbe() {
            return RequestLocalContextHolder.getTenantId() + "|"
                    + RequestLocalContextHolder.getUserId(String.class);
        }
    }
}
