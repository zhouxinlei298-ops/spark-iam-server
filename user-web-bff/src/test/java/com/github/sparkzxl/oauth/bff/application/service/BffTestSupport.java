package com.github.sparkzxl.oauth.bff.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.iam.bff.BffCsrfTokenService;
import com.github.sparkzxl.iam.core.observability.IamObservabilityEventListener;
import com.github.sparkzxl.iam.oauth2.client.authorization.OAuth2AuthorizationUrlBuilder;
import com.github.sparkzxl.iam.oauth2.client.evidence.ExternalLoginEvidenceStore;
import com.github.sparkzxl.iam.oauth2.client.par.OAuth2ParClient;
import com.github.sparkzxl.iam.oauth2.client.token.OAuth2TokenClient;
import com.github.sparkzxl.iam.oidc.client.OidcAuthorizationRequestService;
import com.github.sparkzxl.iam.oidc.client.flow.OidcClientRegistrationRepository;
import java.util.Collections;
import com.github.sparkzxl.oauth.bff.infrastructure.api.BffAdminApiClient;
import com.github.sparkzxl.oauth.bff.infrastructure.audit.BffTenantSwitchSecurityAuditIngress;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffProperties;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSessionCookieService;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSessionStore;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffTokenRevocation;
import com.github.sparkzxl.oauth.sharedkernel.deployment.DeploymentContract;
import org.springframework.beans.factory.ObjectProvider;

/**
 * BFF测试支持类。
 *
 * @author zhouxinlei
 * @since 2026-09-05
 */
public final class BffTestSupport {

    private BffTestSupport() {
    }

    /**
     * 构造测试部署契约。
     *
     * @return 部署契约
     */
    public static DeploymentContract deploymentContract() {
        return new DeploymentContract("https://console.example.com", "http://127.0.0.1:8701",
                "https://console.example.com/api");
    }

    /**
     * cookie服务。
     *
     * @param properties properties参数
     * @return 处理结果
     */
    public static BffSessionCookieService cookieService(BffProperties properties) {
        return new BffSessionCookieService(properties, null, null);
    }

    /**
     * 转换为ken服务。
     *
     * @param properties             properties参数
     * @param sessionStore           会话存储参数
     * @param registrationRepository 注册Repository参数
     * @param tokenClient            令牌客户端参数
     * @return 处理结果
     */
    public static BffTokenApplicationService tokenService(BffProperties properties,
                                                          BffSessionStore sessionStore,
                                                          OidcClientRegistrationRepository registrationRepository,
                                                          OAuth2TokenClient tokenClient) {
        return new BffTokenApplicationService(properties, sessionStore, registrationRepository,
                tokenClient, new BffCsrfTokenService(), null);
    }

    /**
     * 服务。
     *
     * @param properties                      properties参数
     * @param sessionStore                    会话存储参数
     * @param cookieService                   cookie服务参数
     * @param registrationRepository          注册Repository参数
     * @param oidcAuthorizationRequestService OIDC授权请求服务参数
     * @param urlBuilder                      URL构建器参数
     * @param parClient                       PAR 客户端参数；{@code null} 表示直接参数跳转
     * @param callbackService                 回调服务参数
     * @param evidenceStore                   evidence存储参数
     * @param tokenClient                     令牌客户端参数
     * @param tokenRevocation                 令牌Revocation参数
     * @param listenerProvider                监听器提供方参数
     * @param auditProvider                   审计提供方参数
     * @param adminApiClient                  管理Api客户端参数
     * @return 处理结果
     */
    @SuppressWarnings("unchecked")
    public static BffService service(BffProperties properties,
                                     BffSessionStore sessionStore,
                                     BffSessionCookieService cookieService,
                                     OidcClientRegistrationRepository registrationRepository,
                                     OidcAuthorizationRequestService oidcAuthorizationRequestService,
                                     OAuth2AuthorizationUrlBuilder urlBuilder,
                                     OAuth2ParClient parClient,
                                     BffOidcCallbackService callbackService,
                                     ExternalLoginEvidenceStore evidenceStore,
                                     OAuth2TokenClient tokenClient,
                                     BffTokenRevocation tokenRevocation,
                                     ObjectProvider<IamObservabilityEventListener> listenerProvider,
                                     ObjectProvider<BffTenantSwitchSecurityAuditIngress> auditProvider,
                                     BffAdminApiClient adminApiClient) {
        BffResponseAssembler responseAssembler = new BffResponseAssembler(properties,
                adminApiClient, new ObjectMapper(), deploymentContract());
        BffTokenApplicationService tokenService = tokenService(properties, sessionStore,
                registrationRepository, tokenClient);
        BffAuthenticationApplicationService authenticationService =
                new BffAuthenticationApplicationService(properties, sessionStore, cookieService,
                        registrationRepository, oidcAuthorizationRequestService, urlBuilder, parClient,
                        callbackService, evidenceStore, tokenRevocation, new BffCsrfTokenService(),
                        listenerProvider == null ? null : listenerProvider.getIfAvailable(),
                        responseAssembler);
        TenantSwitchApplicationService tenantSwitchService = new TenantSwitchApplicationService(
                sessionStore, auditProvider, null, responseAssembler);
        BffSessionTokenRevocationSupport tokenRevocationSupport =
                new BffSessionTokenRevocationSupport(tokenRevocation, registrationRepository);
        BffSessionApplicationService sessionService = new BffSessionApplicationService(
                sessionStore, cookieService, tokenRevocationSupport,
                listenerProvider == null ? null : listenerProvider.getIfAvailable(),
                responseAssembler, tenantSwitchService, null);
        return new BffService(authenticationService, sessionService, tenantSwitchService,
                new AdminApiProxyApplicationService(adminApiClient));
    }
}
