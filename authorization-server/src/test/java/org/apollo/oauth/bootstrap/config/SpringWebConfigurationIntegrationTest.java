package org.apollo.oauth.bootstrap.config;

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
import org.apollo.oauth.administration.shared.infrastructure.security.SparkIamAdminBearerInterceptor;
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
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
        "spring.web.interceptor-config-list[0].name=preAuth"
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
        webApplicationContext.getBean(SparkIamAdminBearerInterceptor.class);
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
    void enabledFlagAllowsHumanTokenFromNonMasterClient() throws Exception {
        when(authorizationService.findByToken("signed-token", AuthorizationTokenType.ACCESS_TOKEN))
                .thenReturn(Optional.of(authorization("app-a")));

        mockMvc.perform(get("/admin/probe").header("Authorization", "Bearer signed-token"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
                .andExpect(content().string("42"));

        verify(authorizationService, times(1)).findByToken("signed-token", AuthorizationTokenType.ACCESS_TOKEN);
    }

    private Authorization authorization(String clientId) {
        AuthenticatedIdentity identity = new AuthenticatedIdentity(
                new IdentityPrincipal("42", "alice", "Alice", "alice@example.test", "tenant-a",
                        Collections.emptyMap()),
                Collections.emptySet(), Instant.now(), Collections.emptyMap());
        return new Authorization("auth-id", "family-id", clientId, "42", identity,
                OAuth2Grant.AUTHORIZATION_CODE, Collections.emptySet(),
                new AccessToken("signed-token", Instant.now().minusSeconds(30), Instant.now().plusSeconds(60), false),
                null, Instant.now(), Collections.emptyMap(), null, 0L, null);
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
            SparkIamAdminBearerInterceptor.class})
    static class WebConfiguration {

        @Bean
        AuthorizationService authorizationService() {
            return mock(AuthorizationService.class);
        }

        @Bean
        org.apollo.security.keyring.api.BffTenantContextSigner bffTenantContextSigner() {
            return org.apollo.oauth.keyringtest.KeyringTestSupport.bff("web-boundary-test");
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

        @GetMapping("/health/probe")
        String healthProbe() {
            return "public";
        }
    }
}
