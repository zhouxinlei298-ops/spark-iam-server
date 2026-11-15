package com.github.sparkzxl.oauth.administration.shared.infrastructure.security;

import com.github.sparkzxl.core.constant.BaseContextConstants;
import com.github.sparkzxl.iam.core.audit.IamAuditAttribute;
import com.github.sparkzxl.iam.core.audit.IamAuditEvent;
import com.github.sparkzxl.iam.core.audit.IamAuditEventPublisher;
import com.github.sparkzxl.iam.core.audit.IamAuditEventResult;
import com.github.sparkzxl.iam.core.audit.IamAuditEventType;
import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextManager;
import com.github.sparkzxl.iam.core.context.OauthContextScope;
import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.CredentialGenerationValidator;
import com.github.sparkzxl.iam.server.event.AuthorizationServerCorrelation;
import com.github.sparkzxl.iam.server.token.Authorization;
import com.github.sparkzxl.iam.server.token.AuthorizationService;
import com.github.sparkzxl.iam.server.token.AuthorizationTokenType;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.sharedkernel.security.AdminIdentityContextAttributes;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Pure Bearer boundary for the self-service API ({@code /me/**}).
 *
 * <p>It accepts an {@code Authorization: Bearer} human token, binds the <b>identity
 * tenant</b>（不采信 {@code tenantId} 请求头，不委托工作租户），deliberately does
 * <b>not</b> check {@code userType}（任意登录用户均可自服务本人资源），且默认不校验
 * resource（resource 判定随 A-01 后续单元评估）。</p>
 *
 * <p>失败一律 fail-closed（403）并记录 {@code SELF_SERVICE_BOUNDARY_REJECTED} 审计
 * 事件与含 path 的告警日志。旧 {@code /admin/personal/**} 过渡期继续走 admin 边界
 * （{@code IamAdminBearerInterceptor} 自服务分支），本拦截器只匹配 {@code /me/**}。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class IamSelfServiceInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(IamSelfServiceInterceptor.class);

    private static final String AUTHORIZATION = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";
    private static final String CONTEXT_SCOPE_ATTRIBUTE =
            IamSelfServiceInterceptor.class.getName() + ".contextScope";
    private static final String POLICY_ID = "self-service.boundary";

    /**
     * 宿主定义的稳定审计事件类型：自服务面边界拒绝属宿主登记的访问决策，不进框架常量表。
     */
    private static final IamAuditEventType EVENT_TYPE = IamAuditEventType.of("SELF_SERVICE_BOUNDARY_REJECTED");

    private final AuthorizationService authorizationService;
    private final OauthContextManager oauthContextManager;
    private IamAuditEventPublisher auditEventPublisher = IamAuditEventPublisher.NO_OP;
    private CredentialGenerationValidator generationValidator;

    /**
     * 构造器。
     *
     * @param authorizationService 授权服务参数
     * @param oauthContextManager  OAuth上下文Manager参数
     */
    public IamSelfServiceInterceptor(AuthorizationService authorizationService,
                                     OauthContextManager oauthContextManager) {
        this.authorizationService = authorizationService;
        this.oauthContextManager = oauthContextManager;
    }

    /**
     * 消费可靠安全审计发布器（仅在 {@code spark-iam.security-audit.enabled=true} 时存在）；
     * 未装配时降级 NO_OP，边界判定不受影响。
     *
     * @param publisher 可靠审计发布器，不允许为空
     */
    @Autowired(required = false)
    public void setAuditEventPublisher(IamAuditEventPublisher publisher) {
        this.auditEventPublisher = Objects.requireNonNull(publisher, "publisher");
    }

    /**
     * 消费严格模式校验器，必须在绑定自服务上下文前拒绝旧或未知世代。
     *
     * @param validator 权威在线世代校验器，不允许为空
     */
    @Autowired(required = false)
    public void setCredentialGenerationValidator(CredentialGenerationValidator validator) {
        this.generationValidator = Objects.requireNonNull(validator, "validator");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        String path = request.getRequestURI();
        String token = bearerToken(request);
        if (token == null) {
            return reject(response, SelfServiceBoundaryReason.MISSING_BEARER, null, path);
        }

        Authorization authorization = authorizationService
                .findByToken(token, AuthorizationTokenType.ACCESS_TOKEN).orElse(null);
        if (authorization == null
                || authorization.accessToken() == null
                || !authorization.accessToken().isActive()) {
            return reject(response, SelfServiceBoundaryReason.TOKEN_INACTIVE, authorization, path);
        }
        if (OAuth2Grant.CLIENT_CREDENTIALS.equals(authorization.grantType())) {
            return reject(response, SelfServiceBoundaryReason.CLIENT_CREDENTIALS_TOKEN, authorization, path);
        }
        AuthenticatedIdentity identity = authorization.identity();
        if (identity == null || identity.principal() == null
                || StringUtils.isBlank(identity.principal().subject())) {
            return reject(response, SelfServiceBoundaryReason.IDENTITY_MISSING, authorization, path);
        }
        String identityTenantId = identity.principal().tenantId();
        if (StringUtils.isBlank(identityTenantId)) {
            return reject(response, SelfServiceBoundaryReason.TENANT_MISSING, authorization, path);
        }
        if (generationValidator != null && !generationValidator.isCurrent(identity)) {
            return reject(response, SelfServiceBoundaryReason.CREDENTIAL_GENERATION_STALE, authorization, path);
        }

        // 租户只取身份租户：tenantId 请求头被无条件忽略（不读取、不透传），不委托工作租户
        Map<String, Object> attributes = new LinkedHashMap<>();
        attributes.put(BaseContextConstants.JWT_TOKEN_HEADER, token);
        attributes.put(BaseContextConstants.JWT_KEY_USER_ID, identity.principal().subject());
        attributes.put(BaseContextConstants.JWT_KEY_ACCOUNT, identity.principal().username());
        attributes.put(BaseContextConstants.JWT_KEY_NAME, identity.principal().displayName());
        attributes.put("userType", identity.claims() != null ? identity.claims().get("userType") : null);
        attributes.put(AdminIdentityContextAttributes.IDENTITY, identity);
        OauthContext oauthContext = OauthContext.of(authorization.registeredClientId(),
                        OauthContext.Source.ADMIN_BEARER)
                .withTenantId(TenantId.of(identityTenantId))
                .withAttributes(attributes);
        request.setAttribute(CONTEXT_SCOPE_ATTRIBUTE, oauthContextManager.bind(oauthContext));
        return true;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler,
                                Exception exception) {
        Object scope = request.getAttribute(CONTEXT_SCOPE_ATTRIBUTE);
        if (scope instanceof OauthContextScope) {
            ((OauthContextScope) scope).close();
        }
    }

    private boolean reject(HttpServletResponse response, SelfServiceBoundaryReason reason,
                           Authorization authorization, String path) throws IOException {
        String clientId = authorization == null ? null : authorization.registeredClientId();
        String tenantId = null;
        String subject = null;
        if (authorization != null && authorization.identity() != null
                && authorization.identity().principal() != null) {
            tenantId = authorization.identity().principal().tenantId();
            subject = authorization.identity().principal().subject();
        }
        log.warn("Self-service boundary rejected: reason={}, clientId={}, tenantId={}, path={}",
                reason, clientId, tenantId, path);
        recordRejection(reason, clientId, tenantId, subject);
        response.sendError(HttpServletResponse.SC_FORBIDDEN);
        return false;
    }

    /**
     * 边界拒绝属辅助审计，best-effort：写入失败只记日志，判定本身已由拦截器 fail-closed 保证。
     */
    private void recordRejection(SelfServiceBoundaryReason reason, String clientId, String tenantId,
                                 String subject) {
        try {
            IamAuditEvent.Builder builder = IamAuditEvent.builder(EVENT_TYPE, IamAuditEventResult.DENIED)
                    .clientId(clientId)
                    .correlationId(AuthorizationServerCorrelation.current())
                    .attribute(IamAuditAttribute.POLICY_ID, POLICY_ID)
                    .attribute(IamAuditAttribute.POLICY_DECISION, "DENY")
                    .attribute(IamAuditAttribute.REASON_CODE, reason.name());
            if (StringUtils.isNotBlank(tenantId)) {
                builder.tenantId(TenantId.of(tenantId));
            }
            if (StringUtils.isNotBlank(subject)) {
                builder.actorRef(subject);
            }
            auditEventPublisher.publish(builder.build());
        } catch (RuntimeException exception) {
            log.warn("Self-service boundary audit record failed (best-effort): reason={}, clientId={}",
                    reason, clientId, exception);
        }
    }

    private String bearerToken(HttpServletRequest request) {
        String value = request.getHeader(AUTHORIZATION);
        if (StringUtils.isBlank(value) || value.length() <= BEARER_PREFIX.length()
                || !value.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
            return null;
        }
        String token = value.substring(BEARER_PREFIX.length()).trim();
        return StringUtils.isBlank(token) ? null : token;
    }

    /**
     * 自服务面边界拒绝原因的稳定分类，进入审计 REASON_CODE。
     */
    private enum SelfServiceBoundaryReason {
        /** 缺失 Bearer 凭证。 */
        MISSING_BEARER,
        /** 令牌不存在或未激活。 */
        TOKEN_INACTIVE,
        /** client_credentials 令牌不得代表用户进自服务面。 */
        CLIENT_CREDENTIALS_TOKEN,
        /** 令牌缺少可用的身份主体。 */
        IDENTITY_MISSING,
        /** 身份缺少租户归属。 */
        TENANT_MISSING,
        /** 凭证世代过期或未知。 */
        CREDENTIAL_GENERATION_STALE
    }
}
