package com.github.sparkzxl.oauth.administration.shared.domain.model;

import com.github.sparkzxl.oauth.sharedkernel.deployment.DeploymentContract;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 部署契约形状测试。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-10
 */
class DeploymentContractTest {

    private static final String BROWSER_ORIGIN = "https://console.example.com";

    @Test
    void issuerMayUseNestedSameOriginContextPath() {
        DeploymentContract contract = new DeploymentContract(
                BROWSER_ORIGIN, "http://127.0.0.1:8701", BROWSER_ORIGIN + "/api/authorization-server");

        assertEquals("/api/authorization-server", contract.issuerContextPath());
        assertEquals("console.example.com", contract.primaryHost());
    }

    @Test
    void issuerMustUseBrowserOriginAndCleanContextPath() {
        assertThrows(IllegalArgumentException.class, () -> new DeploymentContract(
                BROWSER_ORIGIN, "http://127.0.0.1:8701", "https://issuer.example.com/api"));
        assertThrows(IllegalArgumentException.class, () -> new DeploymentContract(
                BROWSER_ORIGIN, "http://127.0.0.1:8701", BROWSER_ORIGIN));
        assertThrows(IllegalArgumentException.class, () -> new DeploymentContract(
                BROWSER_ORIGIN, "http://127.0.0.1:8701", BROWSER_ORIGIN + "/api/../authorization-server"));
        assertThrows(IllegalArgumentException.class, () -> new DeploymentContract(
                BROWSER_ORIGIN, "http://127.0.0.1:8701", BROWSER_ORIGIN + "/api?issuer=invalid"));
    }

    @Test
    void nonLoopbackOrSharedInternalUriIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new DeploymentContract(
                BROWSER_ORIGIN, "http://internal.example.com:8701", BROWSER_ORIGIN + "/api"));
        assertThrows(IllegalArgumentException.class, () -> new DeploymentContract(
                BROWSER_ORIGIN, BROWSER_ORIGIN, BROWSER_ORIGIN + "/api"));
    }

    @Test
    void independentHttpsFrontendsNeedNoDeploymentSuffixWhitelist() throws Exception {
        java.util.Map<InteractionPage, String> pages = new java.util.LinkedHashMap<>();
        pages.put(InteractionPage.LOGIN, "/login");
        InteractionFrontendRegistry registry = new InteractionFrontendRegistry(
                DeploymentContractTestSupport.contract(BROWSER_ORIGIN), "spark-user-web",
                java.util.Arrays.asList(new InteractionFrontendRegistry.Frontend(
                        "spark-user-web", java.net.URI.create(BROWSER_ORIGIN), "/tenant/{tenant}", "v1",
                        pages, true), new InteractionFrontendRegistry.Frontend(
                        "platform-web", new java.net.URI("https://platform.example.net"), "/auth/{tenant}", "v1",
                        pages, true)));

        assertEquals("https://platform.example.net", registry.find("platform-web").get().getOrigin().toString());
    }

    private static DeploymentContract contract(String browserOrigin) {
        return DeploymentContractTestSupport.contract(browserOrigin);
    }
}
