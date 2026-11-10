package org.apollo.oauth.iam.authorization.application.service;

import com.github.sparkzxl.iam.core.oauth2.LogoutConfirmationPolicy;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.client.RegisteredClientRepository;
import com.github.sparkzxl.iam.server.logout.TrustedLogoutIntent;
import com.github.sparkzxl.iam.server.logout.TrustedLogoutIntentStore;
import com.github.sparkzxl.iam.spring.web.server.logout.LogoutSsoSession;
import com.github.sparkzxl.iam.spring.web.server.logout.LogoutSsoSessionResolver;
import com.github.sparkzxl.iam.spring.web.server.configuration.AuthorizationServerWebSettings;
import org.apollo.oauth.bootstrap.config.TrustedLogoutIntentProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import javax.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * 可信退出意图签发服务。
 *
 * <p>签发前校验服务凭据、当前 SSO 快照、客户端登记与回调 URI；签发只写共享存储，不撤销会话。
 * 消费由退出端点在校验绑定后条件领取。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-08
 */
@Service
public class TrustedLogoutIntentIssuer {

    private final TrustedLogoutIntentStore store;
    private final RegisteredClientRepository clientRepository;
    private final LogoutSsoSessionResolver ssoSessionResolver;
    private final ObjectProvider<AuthorizationServerWebSettings> webSettings;
    private final TrustedLogoutIntentProperties properties;

    /**
     * 客户端策略提供者；未装配时使用登记策略。
     */
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.github.sparkzxl.iam.spring.web.server.logout.TrustedLogoutIntentPolicyProvider
            policyProvider;

    /**
     * 观测监听器；签发成功时记录审计事件。
     */
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.github.sparkzxl.iam.core.observability.IamObservabilityEventListener
            observabilityListener;

    /**
     * 创建签发服务。
     *
     * @param store 意图存储
     * @param clientRepository 客户端仓库
     * @param ssoSessionResolver SSO 会话解析
     * @param webSettings 部署设置
     * @param properties 签发配置
     */
    public TrustedLogoutIntentIssuer(TrustedLogoutIntentStore store,
                                     RegisteredClientRepository clientRepository,
                                     LogoutSsoSessionResolver ssoSessionResolver,
                                     ObjectProvider<AuthorizationServerWebSettings> webSettings,
                                     TrustedLogoutIntentProperties properties) {
        this.store = store;
        this.clientRepository = clientRepository;
        this.ssoSessionResolver = ssoSessionResolver;
        this.webSettings = webSettings;
        this.properties = properties;
    }

    /**
     * 签发一次性意图。
     *
     * @param request 当前请求
     * @param authorization Bearer 服务凭据
     * @param clientId 客户端
     * @param requestState 原始 state
     * @param postLogoutRedirectUri 回调地址
     * @param originalRequestUri 原始退出请求 URI（不含 intent）
     * @return 意图引用
     */
    public String issue(HttpServletRequest request, String authorization, String clientId,
                        String requestState, String postLogoutRedirectUri,
                        String originalRequestUri) {
        requireAuthorized(authorization);
        LogoutSsoSession sso = ssoSessionResolver.resolve(request).orElseThrow(
                () -> new IllegalArgumentException("no active SSO session"));
        RegisteredClient client;
        try {
            client = clientRepository.findByClientId(clientId);
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException("unknown client", exception);
        }
        if (client == null || !client.postLogoutRedirectUris().contains(postLogoutRedirectUri)) {
            throw new IllegalArgumentException("post logout redirect uri is not registered");
        }
        Instant now = Instant.now();
        Duration ttl = Duration.ofSeconds(properties.getTtlSeconds());
        String effectiveIssuer = sso.issuer() == null
                ? (webSettings.getIfAvailable() == null ? null : webSettings.getIfAvailable().issuer())
                : sso.issuer();
        com.github.sparkzxl.iam.core.oauth2.LogoutConfirmationPolicy policy =
                policyProvider == null ? client.logoutConfirmationPolicy()
                        : policyProvider.policyFor(client.clientId(),
                        client.logoutConfirmationPolicy());
        if (policy == null) {
            policy = client.logoutConfirmationPolicy();
        }
        if (!policy.allowsTrustedIntent()) {
            throw new IllegalArgumentException("trusted logout intent is disabled for client: "
                    + client.clientId());
        }
        TrustedLogoutIntent intent = TrustedLogoutIntent.issue(UUID.randomUUID().toString(),
                effectiveIssuer, sso.subject(), client.clientId(), sso.tenantId(), sso.sessionId(),
                sso.generation(), requestState, originalRequestUri, postLogoutRedirectUri,
                policy.name(), now, now.plus(ttl));
        store.saveIfAbsent(intent, ttl);
        publishIssued(client.clientId(), intent.intentId());
        return intent.intentId();
    }

    private void publishIssued(String clientId, String intentId) {
        com.github.sparkzxl.iam.core.observability.IamObservabilityEventListener listener =
                observabilityListener == null
                        ? com.github.sparkzxl.iam.core.observability.IamObservabilityEventListener.NO_OP
                        : observabilityListener;
        java.util.Map<String, String> attrs =
                com.github.sparkzxl.iam.core.observability.IamObservabilityEvents.attributes();
        attrs.put("clientId", clientId);
        attrs.put("intentId", intentId);
        com.github.sparkzxl.iam.core.observability.IamObservabilityEvents.publish(listener,
                com.github.sparkzxl.iam.core.observability.IamEventCategory.SESSION_LIFECYCLE,
                "logout-intent-issued", null,
                com.github.sparkzxl.iam.core.observability.IamEventResult.SUCCESS, null,
                "trusted logout intent issued", attrs);
    }

    private void requireAuthorized(String authorization) {
        String configured = properties.getServiceToken();
        if (configured == null || configured.trim().length() < 32) {
            throw new IllegalStateException("logout intent service token must contain at least 32 bytes");
        }
        String provided = authorization == null ? "" : authorization.trim();
        if (provided.startsWith("Bearer ")) {
            provided = provided.substring("Bearer ".length()).trim();
        }
        if (!MessageDigest.isEqual(configured.getBytes(StandardCharsets.UTF_8),
                provided.getBytes(StandardCharsets.UTF_8))) {
            throw new IllegalArgumentException("invalid service token");
        }
    }
}
