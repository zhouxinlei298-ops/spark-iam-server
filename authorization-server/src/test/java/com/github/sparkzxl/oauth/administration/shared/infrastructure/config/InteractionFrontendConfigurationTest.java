package com.github.sparkzxl.oauth.administration.shared.infrastructure.config;

import java.net.URI;
import java.util.Collections;
import com.github.sparkzxl.oauth.administration.shared.domain.model.DeploymentContractTestSupport;
import com.github.sparkzxl.oauth.administration.shared.domain.model.InteractionFrontendRegistry;
import com.github.sparkzxl.oauth.administration.shared.domain.model.InteractionPage;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 交互页前端配置装配测试。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-10
 */
class InteractionFrontendConfigurationTest {

    private static final String BROWSER_ORIGIN = "https://console.example.com";

    @Test
    void pageTypeIsMappedBeforePagePathIsUsed() {
        InteractionFrontendRegistry registry = new InteractionFrontendConfiguration()
                .interactionFrontendRegistry(DeploymentContractTestSupport.contract(BROWSER_ORIGIN),
                        properties("ACTIVE", "login", "/oauth/login"));

        assertEquals("spark-user-web", registry.defaultAppId());
        assertEquals("/oauth/login", registry.find("spark-user-web")
                .orElseThrow(IllegalStateException::new)
                .getPagePaths()
                .get(InteractionPage.LOGIN));
    }

    @Test
    void unknownPageTypeAndInvalidStatusFailClosed() {
        assertThrows(IllegalArgumentException.class, () -> new InteractionFrontendConfiguration()
                .interactionFrontendRegistry(DeploymentContractTestSupport.contract(BROWSER_ORIGIN),
                        properties("ACTIVE", "ghost", "/oauth/login")));
        assertThrows(IllegalArgumentException.class, () -> new InteractionFrontendConfiguration()
                .interactionFrontendRegistry(DeploymentContractTestSupport.contract(BROWSER_ORIGIN),
                        properties("PUBLISHED", "login", "/oauth/login")));
    }

    private static ApolloInteractionFrontendsProperties properties(String status, String pageType,
                                                                   String loginPath) {
        ApolloInteractionFrontendsProperties.Page page = new ApolloInteractionFrontendsProperties.Page();
        page.setType(pageType);
        page.setPath(loginPath);
        ApolloInteractionFrontendsProperties.Frontend frontend = new ApolloInteractionFrontendsProperties.Frontend();
        frontend.setAppId("spark-user-web");
        frontend.setOrigin(URI.create(BROWSER_ORIGIN));
        frontend.setBasePath("/");
        frontend.setContractVersion("v1");
        frontend.setPages(Collections.singletonList(page));
        frontend.setStatus(status);
        ApolloInteractionFrontendsProperties properties = new ApolloInteractionFrontendsProperties();
        properties.setDefaultAppId("spark-user-web");
        properties.setFrontends(Collections.singletonList(frontend));
        return properties;
    }
}
