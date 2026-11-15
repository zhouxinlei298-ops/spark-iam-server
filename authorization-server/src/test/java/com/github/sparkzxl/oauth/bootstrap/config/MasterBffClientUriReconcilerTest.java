package com.github.sparkzxl.oauth.bootstrap.config;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClient;
import com.github.sparkzxl.oauth.administration.shared.domain.model.DeploymentContractTestSupport;
import com.github.sparkzxl.oauth.administration.shared.domain.model.InteractionFrontendRegistry;
import com.github.sparkzxl.oauth.administration.shared.domain.model.InteractionPage;
import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * master BFF 回调地址必须从 spark-user-web 前端登记项幂等派生，并在数据异常时阻断启动。
 */
class MasterBffClientUriReconcilerTest {

    private static final String BROWSER_ORIGIN = "https://console.example.test";
    private static final String REDIRECT_URI = BROWSER_ORIGIN + "/api/bff/callback";
    private static final String LOGOUT_REDIRECT_URI = BROWSER_ORIGIN + "/api/bff/logout-callback";

    private final ApplicationClientRepository repository = mock(ApplicationClientRepository.class);

    @Test
    void reconcilesMasterBffRedirectUrisFromApolloUserWebFrontend() {
        when(repository.getByAppId("master")).thenReturn(client(
                "http://old.example.test/api/bff/callback", "http://old.example.test/api/bff/logout-callback"));
        when(repository.updateRedirectUrisByAppId(eq("master"), eq(REDIRECT_URI), eq(LOGOUT_REDIRECT_URI),
                any(LocalDateTime.class), eq(0L))).thenReturn(1);

        reconciler(DeploymentContractTestSupport.registry(BROWSER_ORIGIN)).run(null);

        verify(repository).updateRedirectUrisByAppId(eq("master"), eq(REDIRECT_URI), eq(LOGOUT_REDIRECT_URI),
                any(LocalDateTime.class), eq(0L));
    }

    @Test
    void doesNotWriteWhenMasterBffRedirectUrisAlreadyMatch() {
        when(repository.getByAppId("master"))
                .thenReturn(client(REDIRECT_URI, LOGOUT_REDIRECT_URI));

        reconciler(DeploymentContractTestSupport.registry(BROWSER_ORIGIN)).run(null);

        verify(repository, never()).updateRedirectUrisByAppId(any(), any(), any(), any(), any());
    }

    @Test
    void missingMasterClientRowBlocksStartup() {
        when(repository.getByAppId("master")).thenReturn(null);

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> reconciler(DeploymentContractTestSupport.registry(BROWSER_ORIGIN)).run(null));

        assertEquals("master BFF client is missing", exception.getMessage());
        verify(repository, never()).updateRedirectUrisByAppId(any(), any(), any(), any(), any());
    }

    @Test
    void nonApolloUserWebDefaultFrontendBlocksStartup() {
        Map<InteractionPage, String> pages = new LinkedHashMap<>();
        pages.put(InteractionPage.LOGIN, "/auth/login");
        InteractionFrontendRegistry registry = new InteractionFrontendRegistry(
                DeploymentContractTestSupport.contract(BROWSER_ORIGIN), "other-web",
                Collections.singletonList(new InteractionFrontendRegistry.Frontend(
                        "other-web", java.net.URI.create(BROWSER_ORIGIN), "/tenant/{tenant}", "v1", pages, true)));

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> reconciler(registry).run(null));

        assertEquals("BFF frontend must be the default interaction frontend: spark-user-web",
                exception.getMessage());
    }

    private MasterBffClientUriReconciler reconciler(InteractionFrontendRegistry registry) {
        return new MasterBffClientUriReconciler(registry, repository);
    }

    private static ApplicationClient client(String redirectUri, String logoutRedirectUri) {
        return new ApplicationClient()
                .setId(100L)
                .setTenantId("master")
                .setAppId("master")
                .setRedirectUri(StringUtils.defaultString(redirectUri))
                .setLogoutRedirectUri(StringUtils.defaultString(logoutRedirectUri));
    }
}
