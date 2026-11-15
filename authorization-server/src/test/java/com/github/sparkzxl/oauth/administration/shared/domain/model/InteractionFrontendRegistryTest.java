package com.github.sparkzxl.oauth.administration.shared.domain.model;

import java.net.URI;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import com.github.sparkzxl.oauth.sharedkernel.deployment.DeploymentContract;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 交互页前端登记与租户绑定解析测试。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-10
 */
class InteractionFrontendRegistryTest {

    private static final String BROWSER_ORIGIN = "https://console.example.com";

    @Test
    void controlledErrorPagePathIsConfigurablePerFrontend() {
        // 默认路径：登记项未声明 error-path 时仍指向默认前端的 /auth/error（无租户公共页族）。
        InteractionFrontendRegistry registry = registry(frontend("spark-user-web", "/tenant/{tenant}", true));
        assertEquals(URI.create(BROWSER_ORIGIN + "/auth/error?error=invalid_interaction&tenant=tenant-a"),
                registry.errorUrl("invalid_interaction", "tenant-a"));

        // 自定义路径：异常页只在某个前端存在时，按该前端声明的路径生成地址。
        InteractionFrontendRegistry custom = new InteractionFrontendRegistry(
                DeploymentContractTestSupport.contract(BROWSER_ORIGIN), "spark-user-web",
                Collections.singletonList(new InteractionFrontendRegistry.Frontend("spark-user-web",
                        URI.create(BROWSER_ORIGIN), "/tenant/{tenant}", "v1", pages(),
                        "/auth-center/error", true)));
        assertEquals(URI.create(BROWSER_ORIGIN + "/auth-center/error?error=invalid_interaction"),
                custom.errorUrl("invalid_interaction", null));

        // 指定承载前端：已知用户所在前端时落在该前端上；未登记或 DRAIN 时回退默认前端。
        InteractionFrontendRegistry multi = new InteractionFrontendRegistry(
                DeploymentContractTestSupport.contract(BROWSER_ORIGIN), "spark-user-web",
                Arrays.asList(new InteractionFrontendRegistry.Frontend("spark-user-web",
                                URI.create(BROWSER_ORIGIN), "/tenant/{tenant}", "v1", pages(), true),
                        new InteractionFrontendRegistry.Frontend("platform-web",
                                URI.create("https://platform.example.com"), "/{tenant}", "v1", pages(),
                                "/auth/error", true)));
        assertEquals(URI.create("https://platform.example.com/auth/error?error=invalid_interaction&tenant=tenant-a"),
                multi.errorUrl("platform-web", "invalid_interaction", "tenant-a"));
        assertEquals(URI.create(BROWSER_ORIGIN + "/auth/error?error=invalid_interaction"),
                multi.errorUrl("unregistered-web", "invalid_interaction", null));
    }

    @Test
    void invalidErrorPathFailsClosed() {
        assertThrows(IllegalArgumentException.class, () -> registry(new InteractionFrontendRegistry.Frontend(
                "spark-user-web", URI.create(BROWSER_ORIGIN), "/tenant/{tenant}", "v1", pages(),
                "oauth/error", true)));
        assertThrows(IllegalArgumentException.class, () -> registry(new InteractionFrontendRegistry.Frontend(
                "spark-user-web", URI.create(BROWSER_ORIGIN), "/tenant/{tenant}", "v1", pages(),
                "/oauth/error?debug=1", true)));
    }

    @Test
    void defaultFrontendMustBeActiveAndEqualBrowserOrigin() {
        assertThrows(IllegalArgumentException.class, () -> registry(
                new InteractionFrontendRegistry.Frontend("spark-user-web", URI.create(BROWSER_ORIGIN),
                        "/tenant/{tenant}", "v1", pages(), false)));
        assertThrows(IllegalArgumentException.class, () -> registry(
                new InteractionFrontendRegistry.Frontend("spark-user-web", URI.create("https://other.example.com"),
                        "/tenant/{tenant}", "v1", pages(), true)));
    }

    @Test
    void intranetHttpFrontendOriginIsAccepted() {
        InteractionFrontendRegistry intranet = new InteractionFrontendRegistry(
                DeploymentContractTestSupport.contract("http://iam.intranet.example.net"), "spark-user-web",
                Collections.singletonList(new InteractionFrontendRegistry.Frontend("spark-user-web",
                        URI.create("http://iam.intranet.example.net"), "/tenant/{tenant}", "v1", pages(), true)));
        assertEquals(URI.create("http://iam.intranet.example.net/tenant/tenant-a/auth/login"),
                intranet.pageUrl(null, "tenant-a", InteractionPage.LOGIN));
    }

    @Test
    void duplicateKeysAndMalformedEntriesFailClosed() {
        assertThrows(IllegalArgumentException.class, () -> new InteractionFrontendRegistry(
                DeploymentContractTestSupport.contract(BROWSER_ORIGIN), "spark-user-web",
                Collections.singletonList(new InteractionFrontendRegistry.Frontend("spark-user-web",
                        URI.create("iam.intranet.example.net"), "/tenant/{tenant}", "v1", pages(), true))));
        assertThrows(IllegalArgumentException.class, () -> new InteractionFrontendRegistry(
                DeploymentContractTestSupport.contract(BROWSER_ORIGIN), "spark-user-web",
                Arrays.asList(frontend("spark-user-web", "/tenant/{tenant}", true),
                        frontend("spark-user-web", "/tenant/{tenant}", true))));
        assertThrows(IllegalArgumentException.class, () -> new InteractionFrontendRegistry(
                DeploymentContractTestSupport.contract(BROWSER_ORIGIN), "spark-user-web",
                Collections.singletonList(frontend("spark-user-web", "/auth-center/", true))));
        assertThrows(IllegalArgumentException.class, () -> new InteractionFrontendRegistry(
                DeploymentContractTestSupport.contract(BROWSER_ORIGIN), "spark-user-web",
                Collections.singletonList(frontend("spark-user-web", "/auth-center/{tenant}/{tenant}", true))));
        assertThrows(IllegalArgumentException.class, () -> new InteractionFrontendRegistry(
                DeploymentContractTestSupport.contract(BROWSER_ORIGIN), "spark-user-web",
                Collections.singletonList(frontend("spark-user-web", "/{tenant}/{tenant}", true))));
        assertThrows(IllegalArgumentException.class, () -> new InteractionFrontendRegistry(
                DeploymentContractTestSupport.contract(BROWSER_ORIGIN), "spark-user-web",
                Collections.singletonList(new InteractionFrontendRegistry.Frontend("spark-user-web",
                        URI.create(BROWSER_ORIGIN), "/tenant/{tenant}", "v2", pages(), true))));
        assertThrows(IllegalArgumentException.class, () -> new InteractionFrontendRegistry(
                DeploymentContractTestSupport.contract(BROWSER_ORIGIN), "spark-user-web",
                Collections.singletonList(new InteractionFrontendRegistry.Frontend("spark-user-web",
                        URI.create(BROWSER_ORIGIN), "/tenant/{tenant}", "v1",
                        pagePaths("/oauth//login"), true))));
    }

    @Test
    void missingDisabledAndDrainBindingsUseTheDefaultFrontend() {
        InteractionFrontendRegistry registry = registry(defaultFrontend());
        URI expected = URI.create(BROWSER_ORIGIN + "/tenant/tenant-a/auth/login");

        assertEquals(expected, registry.pageUrl(null, "tenant-a", InteractionPage.LOGIN));
        assertEquals(expected, registry.pageUrl(binding("tenant-a", "spark-user-web",
                TenantFrontendBindingStatus.DISABLED), "tenant-a", InteractionPage.LOGIN));

        DeploymentContract platformContract = DeploymentContractTestSupport.contract(BROWSER_ORIGIN);
        InteractionFrontendRegistry draining = new InteractionFrontendRegistry(platformContract, "spark-user-web",
                Arrays.asList(defaultFrontend(), frontend("platform-web",
                        "https://platform.frontends.example.com", "/auth/{tenant}", false)));
        assertEquals(expected, draining.pageUrl(binding("tenant-a", "platform-web",
                TenantFrontendBindingStatus.PUBLISHED), "tenant-a", InteractionPage.LOGIN));
    }

    @Test
    void draftUnregisteredAndUnsupportedPublishedBindingsFailClosed() {
        InteractionFrontendRegistry registry = registry(defaultFrontend());

        assertThrows(IllegalStateException.class, () -> registry.pageUrl(
                binding("tenant-a", "spark-user-web", TenantFrontendBindingStatus.DRAFT),
                "tenant-a", InteractionPage.LOGIN));
        assertThrows(IllegalStateException.class, () -> registry.pageUrl(
                binding("tenant-a", "ghost", TenantFrontendBindingStatus.PUBLISHED),
                "tenant-a", InteractionPage.LOGIN));
        InteractionFrontendRegistry limited = registry(
                new InteractionFrontendRegistry.Frontend("spark-user-web", URI.create(BROWSER_ORIGIN),
                        "/tenant/{tenant}",
                        "v1", pagePathsFor(InteractionPage.LOGIN), true));
        assertThrows(IllegalStateException.class, () -> limited.pageUrl(
                binding("tenant-a", "spark-user-web", TenantFrontendBindingStatus.PUBLISHED),
                "tenant-a", InteractionPage.REGISTER));
    }

    @Test
    void optionalTenantPathTemplatesBuildControlledUrls() {
        DeploymentContract contract = DeploymentContractTestSupport.contract(BROWSER_ORIGIN);
        InteractionFrontendRegistry registry = new InteractionFrontendRegistry(contract, "spark-user-web",
                Arrays.asList(defaultFrontend(), frontend("platform-web",
                        "https://platform.frontends.example.com", "/auth-center", true)));

        assertEquals(URI.create(BROWSER_ORIGIN + "/tenant/tenant-a/auth/consent"),
                registry.pageUrl(null, "tenant-a", InteractionPage.CONSENT));
        assertEquals(URI.create("https://platform.frontends.example.com/auth-center/auth/login"),
                registry.pageUrl(binding("tenant-a", "platform-web", TenantFrontendBindingStatus.PUBLISHED),
                        "tenant-a", InteractionPage.LOGIN));
    }

    @Test
    void rootBasePathDoesNotAppendTenantSegment() {
        InteractionFrontendRegistry registry = registry(
                new InteractionFrontendRegistry.Frontend("spark-user-web", URI.create(BROWSER_ORIGIN),
                        "/", "v1", pages(), true));

        assertEquals(URI.create(BROWSER_ORIGIN + "/auth/login"),
                registry.pageUrl(null, "tenant-a", InteractionPage.LOGIN));
    }

    @Test
    void configuredPagePathsFollowTheFrontendRouteContract() {
        DeploymentContract contract = DeploymentContractTestSupport.contract(BROWSER_ORIGIN);
        Map<InteractionPage, String> paths = new LinkedHashMap<>();
        paths.put(InteractionPage.LOGIN, "/oauth/login");
        paths.put(InteractionPage.REGISTER, "/public/register");
        InteractionFrontendRegistry.Frontend frontend = new InteractionFrontendRegistry.Frontend(
                "platform-web", URI.create("https://platform.frontends.example.com"), "/auth/{tenant}", "v1",
                paths, true);
        InteractionFrontendRegistry registry = new InteractionFrontendRegistry(contract, "spark-user-web",
                Arrays.asList(defaultFrontend(), frontend));

        assertEquals(URI.create(
                        "https://platform.frontends.example.com/auth/tenant-a/oauth/login"),
                registry.pageUrl(binding("tenant-a", "platform-web", TenantFrontendBindingStatus.PUBLISHED),
                        "tenant-a", InteractionPage.LOGIN));
        assertEquals(URI.create(
                        "https://platform.frontends.example.com/auth/tenant-a/public/register"),
                registry.pageUrl(binding("tenant-a", "platform-web", TenantFrontendBindingStatus.PUBLISHED),
                        "tenant-a", InteractionPage.REGISTER));
    }

    @Test
    void hashRouterPageAndErrorPathsAreAccepted() {
        Map<InteractionPage, String> pages = pages();
        pages.put(InteractionPage.LOGIN, "/#/auth/login");
        InteractionFrontendRegistry registry = new InteractionFrontendRegistry(
                DeploymentContractTestSupport.contract(BROWSER_ORIGIN), "spark-user-web",
                Collections.singletonList(new InteractionFrontendRegistry.Frontend(
                        "spark-user-web", URI.create(BROWSER_ORIGIN), "/", "v1", pages,
                        "/#/auth/error", true)));

        assertEquals(URI.create(BROWSER_ORIGIN + "/#/auth/login"),
                registry.pageUrl(null, "tenant-a", InteractionPage.LOGIN));
        assertEquals(URI.create(BROWSER_ORIGIN + "/#/auth/error?error=invalid_interaction&tenant=tenant-a"),
                registry.errorUrl("invalid_interaction", "tenant-a"));
    }

    @Test
    void malformedHashRouterPathsFailClosed() {
        assertThrows(IllegalArgumentException.class, () -> registry(
                new InteractionFrontendRegistry.Frontend("spark-user-web", URI.create(BROWSER_ORIGIN),
                        "/", "v1", pagePaths("/#//login"), true)));
        assertThrows(IllegalArgumentException.class, () -> registry(
                new InteractionFrontendRegistry.Frontend("spark-user-web", URI.create(BROWSER_ORIGIN),
                        "/", "v1", pagePaths("/#/auth/login#/ghost"), true)));
        assertThrows(IllegalArgumentException.class, () -> registry(
                new InteractionFrontendRegistry.Frontend("spark-user-web", URI.create(BROWSER_ORIGIN),
                        "/", "v1", pages(), "/#/auth/error?debug=1", true)));
    }

    @Test
    void registryLookupIsReadOnlyAndKeySensitive() {
        InteractionFrontendRegistry registry = registry(defaultFrontend());

        assertTrue(registry.contains("spark-user-web"));
        assertFalse(registry.contains("Ghost"));
        assertEquals(Optional.empty(), registry.find("missing"));
        assertEquals("spark-user-web", registry.defaultAppId());
    }

    private static InteractionFrontendRegistry registry(InteractionFrontendRegistry.Frontend frontend) {
        return new InteractionFrontendRegistry(DeploymentContractTestSupport.contract(BROWSER_ORIGIN),
                "spark-user-web", Collections.singletonList(frontend));
    }

    private static InteractionFrontendRegistry.Frontend defaultFrontend() {
        return frontend("spark-user-web", "/tenant/{tenant}", true);
    }

    private static InteractionFrontendRegistry.Frontend frontend(String appId, String basePath, boolean active) {
        return new InteractionFrontendRegistry.Frontend(appId, URI.create(BROWSER_ORIGIN), basePath, "v1",
                pages(), active);
    }

    private static InteractionFrontendRegistry.Frontend frontend(String appId, String origin, String basePath,
                                                                 boolean active) {
        return new InteractionFrontendRegistry.Frontend(appId, URI.create(origin), basePath, "v1",
                pages(), active);
    }

    private static Map<InteractionPage, String> pages() {
        return pagePathsFor(InteractionPage.values());
    }

    private static Map<InteractionPage, String> pagePathsFor(InteractionPage... supported) {
        Map<InteractionPage, String> paths = new LinkedHashMap<>();
        for (InteractionPage page : supported) {
            paths.put(page, "/auth/" + page.routeName());
        }
        return paths;
    }

    private static Map<InteractionPage, String> pagePaths(String loginPath) {
        Map<InteractionPage, String> paths = pagePathsFor(InteractionPage.LOGIN);
        paths.put(InteractionPage.LOGIN, loginPath);
        return paths;
    }

    private static TenantFrontendBindingSnapshot binding(String tenant, String appId,
                                                         TenantFrontendBindingStatus status) {
        return new TenantFrontendBindingSnapshot(tenant, appId, status, 1, 1);
    }
}
