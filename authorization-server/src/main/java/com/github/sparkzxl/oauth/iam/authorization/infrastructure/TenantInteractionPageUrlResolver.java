package com.github.sparkzxl.oauth.iam.authorization.infrastructure;

import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.client.RegisteredClientNotFoundException;
import com.github.sparkzxl.iam.server.client.RegisteredClientRepository;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionPage;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionPageRequest;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionPageResolver;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionType;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.shared.contract.application.LoginPolicySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantFrontendBindingQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantLoginPolicyQuery;
import com.github.sparkzxl.oauth.administration.shared.domain.model.InteractionFrontendRegistry;
import com.github.sparkzxl.oauth.administration.shared.domain.model.InteractionPage;
import com.github.sparkzxl.oauth.sharedkernel.application.ApplicationId;
import org.springframework.stereotype.Component;

import java.net.URI;

/**
 * <p>
 * 租户授权交互页面地址解析器
 * </p>
 * <p>先校验 OAuth client、租户登录策略和租户归属一致，再解析到固定的租户登录、Consent 或附加验证页面路径。
 * 可信 client 缺失或前端登记契约未承接该交互类型时返回 {@code null}，由框架保留内置交互响应行为
 * （不下发外部 location），本解析器不自行维护静态页面地址。</p>
 * <p>拒绝分支不抛异常：按 {@code WARN} 记录带原因的单条日志（只记脱敏后的标识与原因，不记录交互凭据），
 * 并返回默认前端的统一受控 OAuth 异常页地址，由页面按错误分类给出友好提示与处理措施。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-26 22:28:00
 */
@Component
@Slf4j
public class TenantInteractionPageUrlResolver implements AuthorizationInteractionPageResolver {

    private final TenantLoginPolicyQuery policyQuery;

    private final RegisteredClientRepository registeredClientRepository;

    private final TenantFrontendBindingQuery frontendBindingQuery;
    private final InteractionFrontendRegistry frontendRegistry;

    /**
     * 创建租户授权交互页面地址解析器
     *
     * @param policyQuery                租户登录策略查询
     * @param registeredClientRepository 注册客户端仓储
     * @param frontendBindingQuery          租户前端绑定查询
     * @param frontendRegistry              前端登记表
     */
    public TenantInteractionPageUrlResolver(TenantLoginPolicyQuery policyQuery,
                                            RegisteredClientRepository registeredClientRepository,
                                            TenantFrontendBindingQuery frontendBindingQuery,
                                            InteractionFrontendRegistry frontendRegistry) {
        this.policyQuery = policyQuery;
        this.registeredClientRepository = registeredClientRepository;
        this.frontendBindingQuery = frontendBindingQuery;
        this.frontendRegistry = frontendRegistry;
    }

    /**
     * 按可信 OAuth client 解析交互页面地址
     *
     * @param type     交互类型
     * @param clientId OAuth client ID
     * @return 租户交互页面地址；解析失败时返回受控异常页地址，无法构造时为 {@code null}
     */
    @Override
    public URI resolve(AuthorizationInteractionType type, String clientId) {
        if (type == null) {
            log.warn("interaction page resolution rejected: interaction type is missing");
            return controlledErrorPage(OAuth2ErrorCodes.INVALID_REQUEST, null);
        }
        if (StringUtils.isBlank(clientId)) {
            // 无可信 client：不下发外部页面地址，框架按内置行为渲染（退出确认走内联 HTML 确认页）。
            return null;
        }
        RegisteredClient client;
        try {
            client = registeredClientRepository.findByClientId(clientId.trim());
        } catch (RegisteredClientNotFoundException exception) {
            log.warn("interaction page resolution rejected: oauth client is not registered, clientId={}", clientId);
            return controlledErrorPage(OAuth2ErrorCodes.INVALID_CLIENT, null);
        }
        LoginPolicySnapshot policy = policyQuery.findByApplicationId(ApplicationId.of(clientId.trim())).orElse(null);
        if (policy == null) {
            log.warn("interaction page resolution rejected: tenant login policy is missing, clientId={}", clientId);
            return controlledErrorPage(OAuth2ErrorCodes.TEMPORARILY_UNAVAILABLE, null);
        }
        Object clientTenant = client.attributes().get("tenant_id");
        String tenant = policy.getTenantId().getValue();
        if (!clientId.trim().equals(policy.getApplicationId().getValue()) || !(clientTenant instanceof String)
                || !tenant.equals(clientTenant)) {
            log.warn("interaction page resolution rejected: client and tenant login policy mismatch, clientId={}, "
                            + "policyApplicationId={}, clientTenant={}, policyTenant={}",
                    clientId, policy.getApplicationId().getValue(),
                    clientTenant instanceof String ? clientTenant : "<absent>", tenant);
            return controlledErrorPage(OAuth2ErrorCodes.INVALID_CLIENT, null);
        }
        InteractionPage interactionPage = InteractionPage.fromAuthorizationInteractionType(type).orElse(null);
        if (interactionPage == null) {
            if (InteractionPage.isFrameworkOwned(type)) {
                // 前端登记契约明确不承接该类型（账号选择 / 自动批准）：返回 null，
                // 由框架保留内置交互响应行为，这不是配置缺口。
                return null;
            }
            // 应该承接却拿不到页面：属交互类型映射缺失或漂移，不能让用户看到框架原样响应。
            log.error("interaction page mapping is missing for a frontend-served interaction type: type={}, "
                    + "clientId={}", type, clientId);
            return controlledErrorPage(OAuth2ErrorCodes.TEMPORARILY_UNAVAILABLE, tenant);
        }
        try {
            return frontendRegistry.pageUrl(frontendBindingQuery.find(tenant, interactionPage.routeName()).
                    orElse(null), tenant, interactionPage);
        } catch (RuntimeException exception) {
            log.warn("interaction page resolution rejected: frontend registry refused the page, clientId={}, "
                            + "tenantId={}, page={}, reason={}",
                    clientId, tenant, interactionPage.routeName(), exception.getMessage());
            return controlledErrorPage(OAuth2ErrorCodes.TEMPORARILY_UNAVAILABLE, tenant);
        }
    }

    /**
     * 按页面解析请求解析交互页面。
     *
     * <p>Flow 的 {@code authentication} 挑战是「选择并完成主体认证」的扩展挑战，其用户页面
     * 语义与内置登录页一致。这里显式映射，避免框架把扩展挑战原样 JSON 暴露给顶级浏览器导航；
     * 其他 Flow 扩展挑战仍交回默认流程，未承接时由两参方法落到受控异常页。</p>
     *
     * @param request 页面解析请求
     * @return 页面解析结果
     */
    @Override
    public AuthorizationInteractionPage resolve(AuthorizationInteractionPageRequest request) {
        if (request != null && "authentication".equals(request.challengeType())) {
            return AuthorizationInteractionPage.of(resolve(AuthorizationInteractionType.LOGIN_REQUIRED,
                    request.clientId()));
        }
        return AuthorizationInteractionPageResolver.super.resolve(request);
    }

    /**
     * 构造受控异常页地址。
     *
     * <p>解析失败时不再抛出协议异常：协议 JSON 与容器错误页都无法给用户可用提示。这里统一返回默认前端的
     * OAuth 异常页地址，由页面按错误分类渲染文案与处理措施；异常页地址构造失败时返回 {@code null}，
     * 交回框架内置行为，避免在兜底路径上再次抛出。</p>
     *
     * @param errorCode 错误分类码
     * @param tenant    已知且合法的租户标识；未知时为空
     * @return 异常页地址；无法构造时为空
     */
    private URI controlledErrorPage(String errorCode, String tenant) {
        try {
            return frontendRegistry.errorUrl(errorCode, tenant);
        } catch (RuntimeException exception) {
            log.error("failed to build controlled oauth error page: tenantId={}, errorCode={}",
                    tenant, errorCode, exception);
            return null;
        }
    }

}
