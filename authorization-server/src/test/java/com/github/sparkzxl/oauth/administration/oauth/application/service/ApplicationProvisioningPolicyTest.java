package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.github.sparkzxl.iam.spring.web.server.configuration.AuthorizationServerEndpointSettings;
import com.github.sparkzxl.iam.spring.web.server.configuration.AuthorizationServerWebSettings;

import java.util.Optional;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationEndpointVO;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClient;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantFrontendBindingQuery;
import com.github.sparkzxl.oauth.administration.shared.domain.model.DeploymentContractTestSupport;
import com.github.sparkzxl.oauth.sharedkernel.deployment.DeploymentContract;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 应用Provisioning策略测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class ApplicationProvisioningPolicyTest {

    @Test
    void buildsTenantLoginPageFromTheApplicationTrustedTenant() {
        AuthorizationServerWebSettings settings = webSettings("https://iam.example.com");
        ApplicationProvisioningPolicy policy = policy(settings, "https://console.example.com");

        ApplicationEndpointVO endpoint = policy.defaultEndpoint(application("AP1", "tenant-a"));

        assertEquals("https://iam.example.com", endpoint.getIssuer());
        assertEquals("https://console.example.com/tenant/tenant-a/auth/login", endpoint.getLoginUrl());
        assertEquals("https://console.example.com/tenant/tenant-a/auth/register", endpoint.getRegisterUrl());
        assertEquals("https://console.example.com/tenant/tenant-a/auth/forgot-password",
                endpoint.getForgotPasswordUrl());
        assertEquals("https://iam.example.com/oauth/authorize", endpoint.getAuthorizationUrl());
        assertEquals("tenant-a", endpoint.getTenantId());
    }

    @Test
    void rejectsApplicationWithoutTrustedTenantOrUnsafeTenantSlug() {
        ApplicationProvisioningPolicy policy = policy(webSettings("https://iam.example.com"),
                "https://console.example.com");

        assertThrows(IllegalArgumentException.class, () -> policy.defaultEndpoint(application("AP1", null)));
        assertThrows(IllegalArgumentException.class, () -> policy.defaultEndpoint(application("AP1", "../master")));
    }

    @Test
    void serverApplicationDefaultsExcludeExtensionPasswordAndWriteNoCallbackFields() {
        ApplicationProvisioningPolicy policy = policy(webSettings("https://iam.example.com"),
                "https://console.example.com");
        Application application = application("AP1", "tenant-a");
        application.setAppType("server");

        ApplicationClient client = policy.defaultClient(application);

        // 0008-F-1：Password Grant 不得用于新客户端，新建 SERVER 应用默认授予不含 extension_password
        assertEquals("refresh_token extension_ca", client.getGrantTypes());
        assertFalse(client.getGrantTypes().contains("extension_password"));
        assertEquals("", client.getRedirectUri());
        assertEquals("", client.getLogoutRedirectUri());
    }

    @Test
    void authorizationCodeDefaultsNeverCopyHomepageToCallbacks() {
        ApplicationProvisioningPolicy policy = policy(webSettings("https://iam.example.com"),
                "https://console.example.com");
        Application application = application("AP1", "tenant-a");
        application.setAppType("pc");
        application.setAppUrl("https://client.example.com/callback");

        ApplicationClient client = policy.defaultClient(application);

        assertEquals("authorization_code", client.getGrantTypes());
        assertEquals("", client.getRedirectUri());
        assertEquals("", client.getLogoutRedirectUri());
    }

    private ApplicationProvisioningPolicy policy(AuthorizationServerWebSettings settings, String webIssuer) {
        return new ApplicationProvisioningPolicy(settings,
                (TenantFrontendBindingQuery) (tenantId, page) -> Optional.empty(),
                DeploymentContractTestSupport.registry(webIssuer));
    }

    private AuthorizationServerWebSettings webSettings(String issuer) {
        return AuthorizationServerWebSettings.builder()
                .issuer(issuer)
                .endpoints(AuthorizationServerEndpointSettings.defaults())
                .build();
    }

    private Application application(String appId, String tenantId) {
        Application application = new Application();
        application.setAppId(appId);
        application.setTenantId(tenantId);
        return application;
    }
}
