package com.github.sparkzxl.oauth.iam.authorization.infrastructure.grant;

import com.github.sparkzxl.iam.core.oauth2.ExtensionGrantDescriptor;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ClientAuthenticationMethods;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;
import com.github.sparkzxl.iam.core.oauth2.SocialLoginTicketGrant;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.grant.*;
import com.github.sparkzxl.iam.server.token.endpoint.TokenEndpointRequest;
import com.github.sparkzxl.iam.server.token.endpoint.TokenIssuanceResult;
import com.github.sparkzxl.iam.social.ticket.SocialLoginTicketAuthentication;
import com.github.sparkzxl.iam.social.ticket.SocialLoginTicketExchanger;
import java.util.Optional;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.AuthenticatedIdentitySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.IdentitySnapshotNotFoundException;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.UserIdentityQuery;
import com.github.sparkzxl.oauth.iam.authorization.application.service.LoginAuditApplicationService;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.AuthenticatedIdentitySnapshotMapper;
import com.github.sparkzxl.oauth.sharedkernel.identity.SubjectId;

/**
 * <p>
 * 通过标准 Token Endpoint 兑换 SparkIAM 签发的社交登录票据。
 * </p>
 * <p>
 * 该扩展授权仅允许机密客户端使用。票据代表一个短时有效且绑定客户端的认证事件；
 * 兑换成功后重新加载 Apollo 用户身份快照，确保令牌 Claim 和租户信息来自当前业务数据。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-25 11:39:36
 */
public final class ExtensionAuthorizationSocialLoginTicketGrantHandler implements ExtensionAuthorizationGrantHandler,
        AuthorizationGrantFlowHandler {

    /**
     * 社交登录票据扩展授权的描述、使用范围和令牌签发策略。
     */
    public static final ExtensionGrantDescriptor DESCRIPTOR = SocialLoginTicketGrant.DESCRIPTOR;

    /**
     * Token Endpoint 中承载一次性社交登录票据的参数名。
     */
    private static final String TICKET = "ticket";
    /**
     * 注册客户端属性中可信租户标识的参数名。
     */
    private static final String TENANT_ID = "tenant_id";

    /**
     * 负责校验并一次性兑换社交登录票据的组件。
     */
    private final SocialLoginTicketExchanger ticketExchanger;
    /**
     * 根据票据中的 subject 查询当前用户身份快照。
     */
    private final UserIdentityQuery userIdentityQuery;
    /**
     * 将管理面身份快照转换为授权服务器通用认证身份。
     */
    private final AuthenticatedIdentitySnapshotMapper identityMapper;
    /**
     * 记录社交登录票据授权成功审计的应用服务。
     */
    private final LoginAuditApplicationService loginAuditApplicationService;

    /**
     * 创建社交登录票据扩展授权处理器。
     *
     * @param ticketExchanger              社交登录票据兑换器
     * @param userIdentityQuery            用户身份快照查询服务
     * @param loginAuditApplicationService 登录成功审计应用服务
     */
    public ExtensionAuthorizationSocialLoginTicketGrantHandler(SocialLoginTicketExchanger ticketExchanger,
                                                               UserIdentityQuery userIdentityQuery,
                                                               LoginAuditApplicationService loginAuditApplicationService) {
        this.ticketExchanger = ticketExchanger;
        this.userIdentityQuery = userIdentityQuery;
        this.identityMapper = new AuthenticatedIdentitySnapshotMapper();
        this.loginAuditApplicationService = loginAuditApplicationService;
    }

    /**
     * 返回该处理器支持的扩展授权描述。
     *
     * @return 社交登录票据扩展授权描述
     */
    @Override
    public ExtensionGrantDescriptor descriptor() {
        return DESCRIPTOR;
    }

    /**
     * 校验机密客户端、兑换票据并加载当前用户身份。
     *
     * <p>兑换过程同时校验票据绑定的客户端和租户；票据无效、已消费、跨租户或用户快照不存在时，
     * 统一返回空结果，交由 Token Endpoint 转换为授权失败。</p>
     *
     * @param request Token Endpoint 请求
     * @param client  已完成客户端认证的注册客户端
     * @param scopes  已解析的请求 Scope
     * @return 校验成功时返回通用认证身份，否则返回空结果
     */
    @Override
    public Optional<AuthenticatedIdentity> authenticate(TokenEndpointRequest request, RegisteredClient client,
                                                        Set<String> scopes) {
        String tenantId = tenantId(client);
        String ticket = request == null ? null : request.additionalParameters().get(TICKET);
        if (tenantId == null || StringUtils.isBlank(ticket)) {
            return Optional.empty();
        }
        Optional<SocialLoginTicketAuthentication> authentication = ticketExchanger.exchange(ticket, client.clientId());
        if (!authentication.isPresent()) {
            return Optional.empty();
        }
        String subject = authentication.get().localPrincipal().subject();
        if (!tenantId.equals(authentication.get().localPrincipal().tenantId())) {
            return Optional.empty();
        }
        AuthenticatedIdentitySnapshot identity;
        try {
            identity = userIdentityQuery.findBySubjectId(SubjectId.of(subject));
        } catch (IdentitySnapshotNotFoundException exception) {
            return Optional.empty();
        }
        if (!tenantId.equals(identity.getTenantId().getValue())) {
            return Optional.empty();
        }
        return Optional.of(identityMapper.map(identity));
    }

    /**
     * 社交登录票据是一次性直接授权，不支持恢复交互。
     *
     * @param request Token Endpoint 请求
     * @return 始终返回 {@code false}
     */
    @Override
    public boolean isFlowResumeRequest(TokenEndpointRequest request) {
        return false;
    }

    /**
     * 兑换票据并创建直接授权 Flow 的初始身份。
     *
     * @param context 已完成客户端认证和 Grant 准入校验的授权上下文
     * @return 直接授权 Flow 的启动参数
     * @throws com.github.sparkzxl.iam.server.error.AuthorizationServerException 票据校验失败时抛出
     */
    @Override
    public AuthorizationGrantFlowStart start(AuthorizationGrantContext context) {
        Set<String> scopes = context.issuanceService().resolveRegisteredScopes(
                context.request().scopes(), context.client().scopes());
        Optional<AuthenticatedIdentity> identity = authenticate(context.request(), context.client(), scopes);
        if (!identity.isPresent()) {
            throw new com.github.sparkzxl.iam.server.error.AuthorizationServerException(
                    OAuth2ErrorCodes.INVALID_GRANT, "扩展授权凭证无效");
        }
        return new AuthorizationGrantFlowStart("direct-grant", java.util.Collections.emptyMap(),
                java.util.Collections.emptyMap(), identity.get(), null);
    }

    /**
     * 拒绝恢复社交登录票据授权。
     *
     * @param context 当前授权上下文
     * @return 不返回正常结果
     * @throws com.github.sparkzxl.iam.server.error.AuthorizationServerException 社交票据不支持交互恢复
     */
    @Override
    public AuthorizationGrantFlowResume resume(AuthorizationGrantContext context) {
        throw new com.github.sparkzxl.iam.server.error.AuthorizationServerException(
                OAuth2ErrorCodes.INVALID_REQUEST, "社交登录票据授权不支持交互恢复");
    }

    /**
     * 使用 Flow 建立的身份签发令牌，并记录成功审计。
     *
     * @param context  当前授权上下文
     * @param identity 已完成认证的用户身份
     * @param scopes   首次请求解析并冻结的 Scope
     * @return Access Token 及策略允许时的 Refresh Token
     */
    @Override
    public TokenIssuanceResult complete(AuthorizationGrantContext context, AuthenticatedIdentity identity,
                                        Set<String> scopes) {
        String resource = context.issuanceService().resolveResourceIndicator(context.client(),
                context.request().resource());
        TokenIssuanceResult result = TokenIssuanceResult.ofToken(context.issuanceService().issueTokenPair(
                context.client(), identity, descriptor().grantType(), scopes,
                descriptor().issuancePolicy().refreshTokenEnabled(), resource));
        loginAuditApplicationService.recordSocialLoginTicketSuccess(Long.valueOf(identity.principal().subject()),
                identity.principal().tenantId());
        return result;
    }

    /**
     * 从注册客户端属性中读取可信租户标识。
     *
     * @param client 注册客户端
     * @return 机密客户端的非空租户标识；客户端不可信或未配置时返回 {@code null}
     */
    private String tenantId(RegisteredClient client) {
        if (client == null
                || !OAuth2ClientAuthenticationMethods.isClientSecretAuthentication(client.clientAuthenticationMethod())) {
            return null;
        }
        Object tenantId = client.attributes().get(TENANT_ID);
        return tenantId instanceof String && StringUtils.isNotBlank((String) tenantId) ? (String) tenantId : null;
    }
}
