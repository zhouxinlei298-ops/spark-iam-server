package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextHolder;
import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.client.RegisteredClientNotFoundException;
import com.github.sparkzxl.iam.server.client.RegisteredClientRepository;
import com.github.sparkzxl.iam.server.client.auth.ClientAuthenticationProvider;
import com.github.sparkzxl.iam.server.client.auth.ClientAuthenticationRequest;
import com.github.sparkzxl.iam.server.client.auth.ClientAuthenticationResult;
import java.util.Optional;
import javax.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ClientAuthenticationSecurityGuard;
import com.github.sparkzxl.oauth.iam.shared.context.ApolloOauthContextBinder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * <p>
 * 在客户端凭证校验前后执行 Apollo 租户安全策略的认证提供者装饰器。
 * </p>
 *
 * <p>
 * 本实现先解析注册客户端，仅信任其持久化的 {@code tenant_id} 属性；在委托实际凭证校验前调用安全
 * guard，并根据真实认证结果记录失败次数或重置状态，以便按租户和客户端实施认证失败控制。认证决策不使用
 * 请求携带的租户信息。
 * </p>
 *
 * <p>认证成功后只做一次<b>一致性断言</b>（P3）：若本请求已被协议边界绑定上下文，其租户必须与已认证
 * 客户端的持久化租户一致；不一致时以 {@code invalid_client} fail-closed，且不向客户端泄露"上下文与
 * 客户端租户不一致"的内部原因。此处不做 enrich、不重新绑定上下文——绑定只发生在请求边界。</p>
 *
 * <p>未绑定上下文同样 fail-closed（P3.2 收紧）：协议端点（token / introspection / revocation）必须由
 * 请求边界绑定一次上下文；缺失说明端点白名单、解析器或宿主端口未装配，此时拒绝认证而不是"无上下文放行"。
 * 部署形态由 {@code OauthContextBindingStartupValidator} 在启动期先行校验。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @see ClientAuthenticationProvider
 * @see ClientAuthenticationSecurityGuard
 * @since 2026-09-08 09:51:14
 */
@Slf4j
public final class PolicyEnforcingClientAuthenticationProvider implements ClientAuthenticationProvider {

    private final RegisteredClientRepository clientRepository;
    private final ClientAuthenticationProvider delegate;
    private final ClientAuthenticationSecurityGuard guard;

    /**
     * PolicyEnforcingClientAuthenticationProvider构造器。
     *
     * @param clientRepository 客户端Repository参数
     * @param delegate         delegate参数
     * @param guard            防护参数
     */
    public PolicyEnforcingClientAuthenticationProvider(RegisteredClientRepository clientRepository,
                                                       ClientAuthenticationProvider delegate,
                                                       ClientAuthenticationSecurityGuard guard) {
        this.clientRepository = clientRepository;
        this.delegate = delegate;
        this.guard = guard;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean supports(String method) {
        return delegate.supports(method);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ClientAuthenticationResult authenticate(ClientAuthenticationRequest request) {
        if (request == null) {
            return ClientAuthenticationResult.failure(OAuth2ErrorCodes.INVALID_CLIENT, "Missing client_id");
        }
        RegisteredClient registeredClient;
        try {
            registeredClient = clientRepository.findByClientId(request.clientId());
        } catch (RegisteredClientNotFoundException exception) {
            return ClientAuthenticationResult.failure(OAuth2ErrorCodes.INVALID_CLIENT, "Unknown client");
        }
        Object tenantAttribute = registeredClient.attributes().get("tenant_id");
        if (!(tenantAttribute instanceof String) || StringUtils.isBlank((String) tenantAttribute)) {
            return ClientAuthenticationResult.failure(OAuth2ErrorCodes.INVALID_CLIENT, "Client authentication failed");
        }
        String tenantId = ((String) tenantAttribute).trim();
        // 策略行在本组件里只解析一次：判定阶段加载，记账/重置阶段复用（见 ClientAuthenticationSecurityGuard）。
        ClientAuthenticationSecurityGuard.ClientAuthDecision decision =
                guard.allows(tenantId, registeredClient.clientId(), clientIp());
        if (!decision.allowed()) {
            return ClientAuthenticationResult.failure(OAuth2ErrorCodes.INVALID_CLIENT,
                    "Client authentication temporarily unavailable");
        }
        ClientAuthenticationResult result = delegate.authenticate(request);
        if (result.isSuccess()) {
            guard.reset(decision);
            return assertBoundContextMatchesAuthenticatedClient(registeredClient.clientId(), tenantId, result);
        } else {
            guard.recordFailure(decision);
        }
        return result;
    }

    /**
     * 断言本请求已绑定的上下文租户与已认证客户端的持久化租户一致。
     *
     * @param authenticatedClientId 已认证客户端 ID（仅用于日志）
     * @param trustedTenantId       已认证客户端的持久化租户
     * @param result                已成功的客户端认证结果
     * @return 一致时原样返回认证结果；缺失上下文或不一致时返回 {@code invalid_client} 失败
     */
    private ClientAuthenticationResult assertBoundContextMatchesAuthenticatedClient(String authenticatedClientId,
                                                                                    String trustedTenantId,
                                                                                    ClientAuthenticationResult result) {
        Optional<OauthContext> boundContext = OauthContextHolder.current();
        if (!boundContext.isPresent()) {
            log.warn("No oauth context bound at the protocol boundary; rejecting client authentication:"
                    + " clientId={}", authenticatedClientId);
            return ClientAuthenticationResult.failure(OAuth2ErrorCodes.INVALID_CLIENT, "Client authentication failed");
        }
        String contextTenantId = boundContext.get().attribute(ApolloOauthContextBinder.TENANT_ID_KEY);
        TenantId typedTenantId = boundContext.get().tenantId();
        boolean reservedTenantMatches = StringUtils.equals(trustedTenantId, contextTenantId);
        boolean typedTenantMatches = typedTenantId != null
                && StringUtils.equals(trustedTenantId, typedTenantId.value());
        if (reservedTenantMatches && typedTenantMatches) {
            return result;
        }
        log.warn("Bound oauth context tenant does not match the authenticated client tenant: clientId={},"
                        + " contextTenant={}, typedTenantId={}",
                boundContext.get().clientId(), contextTenantId,
                typedTenantId == null ? null : typedTenantId.value());
        return ClientAuthenticationResult.failure(OAuth2ErrorCodes.INVALID_CLIENT, "Client authentication failed");
    }

    private String clientIp() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes)) {
            return null;
        }
        HttpServletRequest request = ((ServletRequestAttributes) RequestContextHolder.getRequestAttributes()).getRequest();
        return request.getRemoteAddr();
    }
}
