package com.github.sparkzxl.oauth.iam.authorization.infrastructure;

import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.client.RegisteredClientRepository;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionPage;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionPageRequest;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionType;
import java.lang.reflect.Constructor;
import java.net.URI;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import com.github.sparkzxl.oauth.administration.shared.contract.application.LoginPolicySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantLoginPolicyQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantFrontendBindingQuery;
import com.github.sparkzxl.oauth.administration.shared.domain.model.DeploymentContractTestSupport;
import com.github.sparkzxl.oauth.sharedkernel.application.ApplicationId;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * <p>
 * 租户授权交互页面地址解析器测试
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-26 22:32:00
 */
class TenantInteractionPageUrlResolverTest {

    /**
     * 验证只解析可信 client 所属租户的页面地址。
     */
    @Test
    void resolvesOnlyTheTrustedClientTenantPage() {
        TenantLoginPolicyQuery policyQuery = mock(TenantLoginPolicyQuery.class);
        RegisteredClientRepository clients = mock(RegisteredClientRepository.class);
        when(clients.findByClientId("client-a")).thenReturn(RegisteredClient.builder("client-a")
                .attributes(Collections.singletonMap("tenant_id", "tenant-a")).build());
        when(policyQuery.findByApplicationId(ApplicationId.of("client-a"))).thenReturn(Optional.of(policy("tenant-a")));
        TenantFrontendBindingQuery frontendQuery = mock(TenantFrontendBindingQuery.class);

        TenantInteractionPageUrlResolver resolver = new TenantInteractionPageUrlResolver(policyQuery, clients,
                frontendQuery, DeploymentContractTestSupport.registry("https://console.example.com"));

        assertEquals("https://console.example.com/tenant/tenant-a/auth/consent",
                resolver.resolve(AuthorizationInteractionType.CONSENT_REQUIRED, "client-a").toString());
        assertEquals("https://console.example.com/tenant/tenant-a/auth/logout-confirm",
                resolver.resolve(AuthorizationInteractionType.LOGOUT_CONFIRMATION_REQUIRED, "client-a").toString());
    }

    /**
     * 验证 Flow authentication 扩展挑战按登录页承接，并且沿用完整的租户归属校验。
     */
    @Test
    void mapsFlowAuthenticationChallengeToTheTrustedTenantLoginPage() {
        TenantLoginPolicyQuery policyQuery = mock(TenantLoginPolicyQuery.class);
        RegisteredClientRepository clients = mock(RegisteredClientRepository.class);
        when(clients.findByClientId("client-a")).thenReturn(RegisteredClient.builder("client-a")
                .attributes(Collections.singletonMap("tenant_id", "tenant-a")).build());
        when(policyQuery.findByApplicationId(ApplicationId.of("client-a"))).thenReturn(Optional.of(policy("tenant-a")));
        TenantFrontendBindingQuery frontendQuery = mock(TenantFrontendBindingQuery.class);
        TenantInteractionPageUrlResolver resolver = new TenantInteractionPageUrlResolver(policyQuery, clients,
                frontendQuery, DeploymentContractTestSupport.registry("https://console.example.com"));

        AuthorizationInteractionPage page = resolver.resolve(AuthorizationInteractionPageRequest.builder()
                .challengeType("authentication")
                .clientId("client-a")
                .build());

        assertEquals(URI.create("https://console.example.com/tenant/tenant-a/auth/login"),
                page.location());
        verify(clients, times(1)).findByClientId("client-a");
        verify(policyQuery, times(1)).findByApplicationId(ApplicationId.of("client-a"));
    }

    /**
     * 验证注册 client 租户与策略租户不一致时不下发页面，而是落到统一受控异常页。
     */
    @Test
    void routesClientAndPolicyTenantMismatchToTheControlledErrorPage() {
        TenantLoginPolicyQuery policyQuery = mock(TenantLoginPolicyQuery.class);
        RegisteredClientRepository clients = mock(RegisteredClientRepository.class);
        when(clients.findByClientId("client-a")).thenReturn(RegisteredClient.builder("client-a")
                .attributes(Collections.singletonMap("tenant_id", "tenant-a")).build());
        when(policyQuery.findByApplicationId(ApplicationId.of("client-a"))).thenReturn(Optional.of(policy("tenant-b")));
        TenantFrontendBindingQuery frontendQuery = mock(TenantFrontendBindingQuery.class);

        TenantInteractionPageUrlResolver resolver = new TenantInteractionPageUrlResolver(policyQuery, clients,
                frontendQuery, DeploymentContractTestSupport.registry("https://console.example.com"));

        assertEquals(URI.create("https://console.example.com/auth/error?error=invalid_client"),
                resolver.resolve(AuthorizationInteractionType.LOGIN_REQUIRED, "client-a"));
    }

    /**
     * 验证解析器只依赖 {@link RegisteredClientRepository} 接口。
     *
     * <p>框架用执行域装饰器包装宿主仓储来保证一次请求只真实解析一次客户端；注入具体适配器类型会让装配
     * 得到的装饰器实例无法赋给该字段，等于绕过包装、把重复读取带回来。</p>
     */
    @Test
    void injectsTheRegisteredClientRepositoryInterfaceInsteadOfTheConcreteAdapter() {
        Constructor<?> constructor = TenantInteractionPageUrlResolver.class.getConstructors()[0];
        List<Class<?>> repositoryParameters = Arrays.stream(constructor.getParameterTypes())
                .filter(RegisteredClientRepository.class::isAssignableFrom)
                .collect(Collectors.toList());

        assertTrue(RegisteredClientRepository.class.isInterface());
        assertEquals(Collections.singletonList(RegisteredClientRepository.class), repositoryParameters);
    }

    /**
     * 验证前端契约不承接的授权交互类型不下发外部页面地址。
     *
     * <p>账号选择页不在 v1 前端登记契约内；解析器返回 {@code null}，由框架保留内置交互响应行为，
     * 而不是让业务侧另行维护静态页面地址。</p>
     */
    @Test
    void returnsNoExternalPageForInteractionTypesOutsideTheFrontendContract() {
        TenantLoginPolicyQuery policyQuery = mock(TenantLoginPolicyQuery.class);
        RegisteredClientRepository clients = mock(RegisteredClientRepository.class);
        when(clients.findByClientId("client-a")).thenReturn(RegisteredClient.builder("client-a")
                .attributes(Collections.singletonMap("tenant_id", "tenant-a")).build());
        when(policyQuery.findByApplicationId(ApplicationId.of("client-a"))).thenReturn(Optional.of(policy("tenant-a")));
        TenantFrontendBindingQuery frontendQuery = mock(TenantFrontendBindingQuery.class);

        TenantInteractionPageUrlResolver resolver = new TenantInteractionPageUrlResolver(policyQuery, clients,
                frontendQuery, DeploymentContractTestSupport.registry("https://console.example.com"));

        assertNull(resolver.resolve(AuthorizationInteractionType.ACCOUNT_SELECTION_REQUIRED, "client-a"));
        // 自动批准不是外部页面类型，同样保留框架原交互响应行为。
        assertNull(resolver.resolve(AuthorizationInteractionType.AUTO_APPROVE, "client-a"));
    }

    /**
     * 验证契约未承接的类型仍先做租户归属校验，不因兜底绕过 fail-closed。
     */
    @Test
    void routesUntrustedClientsToTheControlledErrorPageEvenOutsideTheFrontendContract() {
        TenantLoginPolicyQuery policyQuery = mock(TenantLoginPolicyQuery.class);
        RegisteredClientRepository clients = mock(RegisteredClientRepository.class);
        when(clients.findByClientId("client-a")).thenReturn(RegisteredClient.builder("client-a")
                .attributes(Collections.singletonMap("tenant_id", "tenant-a")).build());
        when(policyQuery.findByApplicationId(ApplicationId.of("client-a"))).thenReturn(Optional.of(policy("tenant-b")));
        TenantFrontendBindingQuery frontendQuery = mock(TenantFrontendBindingQuery.class);

        TenantInteractionPageUrlResolver resolver = new TenantInteractionPageUrlResolver(policyQuery, clients,
                frontendQuery, DeploymentContractTestSupport.registry("https://console.example.com"));

        assertEquals(URI.create("https://console.example.com/auth/error?error=invalid_client"),
                resolver.resolve(AuthorizationInteractionType.ACCOUNT_SELECTION_REQUIRED, "client-a"));
    }

    /**
     * 验证单次解析只读取一次客户端与一次登录策略投影。
     *
     * <p>框架在调用本解析器前已经解析过同一 clientId，重复回查仓储会退回到重复读取缺陷。</p>
     */
    @Test
    void resolvesWithASingleClientAndPolicyReadPerCall() {
        TenantLoginPolicyQuery policyQuery = mock(TenantLoginPolicyQuery.class);
        RegisteredClientRepository clients = mock(RegisteredClientRepository.class);
        when(clients.findByClientId("client-a")).thenReturn(RegisteredClient.builder("client-a")
                .attributes(Collections.singletonMap("tenant_id", "tenant-a")).build());
        when(policyQuery.findByApplicationId(ApplicationId.of("client-a"))).thenReturn(Optional.of(policy("tenant-a")));
        TenantFrontendBindingQuery frontendQuery = mock(TenantFrontendBindingQuery.class);

        TenantInteractionPageUrlResolver resolver = new TenantInteractionPageUrlResolver(policyQuery, clients,
                frontendQuery, DeploymentContractTestSupport.registry("https://console.example.com"));

        resolver.resolve(AuthorizationInteractionType.LOGIN_REQUIRED, "client-a");

        verify(clients, times(1)).findByClientId("client-a");
        verify(policyQuery, times(1)).findByApplicationId(ApplicationId.of("client-a"));
    }

    /**
     * 验证缺少可信 client 时不下发外部页面地址，由框架内置行为渲染（退出确认走内联 HTML 确认页）。
     */
    @Test
    void omitsExternalPageWhenClientIdIsMissing() {
        TenantInteractionPageUrlResolver resolver = new TenantInteractionPageUrlResolver(
                mock(TenantLoginPolicyQuery.class), mock(RegisteredClientRepository.class),
                mock(TenantFrontendBindingQuery.class),
                DeploymentContractTestSupport.registry("https://console.example.com"));

        assertNull(resolver.resolve(AuthorizationInteractionType.LOGOUT_CONFIRMATION_REQUIRED, " "));
    }

    private static LoginPolicySnapshot policy(String tenant) {
        return new LoginPolicySnapshot(ApplicationId.of("client-a"), TenantId.of(tenant), "Client", "pc", null,
                "password", null);
    }

}
