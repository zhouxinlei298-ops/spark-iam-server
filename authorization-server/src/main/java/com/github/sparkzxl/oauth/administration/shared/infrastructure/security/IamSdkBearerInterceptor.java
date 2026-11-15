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
import com.github.sparkzxl.iam.server.token.storage.AuthorizationStorageProjection;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.bootstrap.config.SdkApiBoundaryProperties;
import com.github.sparkzxl.oauth.sharedkernel.security.AdminIdentityContextAttributes;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Pure Bearer boundary for the HTTP administration SDK contract
 * ({@code /internal/api/v1/**}).
 *
 * <p>It accepts an {@code Authorization: Bearer} human token forwarded by SDK consumers,
 * binds the <b>identity tenant</b>（不采信 {@code tenantId} 请求头），validates the sdk
 * resource（RFC 8707 {@code authorized_resource}）与按端点推导的 read/write scope，
 * and deliberately does <b>not</b> check {@code userType}——用户级授权由消费方负责。
 * resource/scope 校验由 {@code spark-iam.sdk.enforce-resource} 控制，观察模式下只告警不拒绝。</p>
 *
 * <p>失败一律 fail-closed（403）并记录 {@code SDK_BOUNDARY_REJECTED} 审计事件
 * （clientId/租户/原因）与含 path/userType 的告警日志。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam.sdk", name = "enabled", havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(SdkApiBoundaryProperties.class)
public class IamSdkBearerInterceptor implements HandlerInterceptor, InitializingBean {

    private static final Logger log = LoggerFactory.getLogger(IamSdkBearerInterceptor.class);

    private static final String AUTHORIZATION = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";
    private static final String CONTEXT_SCOPE_ATTRIBUTE =
            IamSdkBearerInterceptor.class.getName() + ".contextScope";
    private static final String POLICY_ID = "sdk.boundary";

    /**
     * 宿主定义的稳定审计事件类型：SDK 面边界拒绝属宿主登记的访问决策，不进框架常量表。
     */
    private static final IamAuditEventType EVENT_TYPE = IamAuditEventType.of("SDK_BOUNDARY_REJECTED");

    /**
     * POST 查询动作后缀（路径末端冒号动作）按 read scope 判定；其余 POST/PUT/PATCH/DELETE 一律 write。
     * 动作名单与 {@code AdministrationPaths} 的查询类常量同源维护，新增查询动作必须同步登记，
     * 未登记的冒号动作按 write 处理（fail-closed）。
     */
    private static final Set<String> READ_ACTIONS = new HashSet<>(Arrays.asList(
            "page", "list", "list-recursive", "count",
            "by-code", "by-username", "by-phone", "by-param", "by-role",
            "routers", "tree", "parent-ids"));

    private final AuthorizationService authorizationService;
    private final OauthContextManager oauthContextManager;
    private final SdkApiBoundaryProperties properties;
    private IamAuditEventPublisher auditEventPublisher = IamAuditEventPublisher.NO_OP;
    private CredentialGenerationValidator generationValidator;

    /**
     * 构造器。
     *
     * @param authorizationService 授权服务参数
     * @param oauthContextManager  OAuth上下文Manager参数
     * @param properties           SDK面边界配置参数
     */
    public IamSdkBearerInterceptor(AuthorizationService authorizationService,
                                   OauthContextManager oauthContextManager,
                                   SdkApiBoundaryProperties properties) {
        this.authorizationService = authorizationService;
        this.oauthContextManager = oauthContextManager;
        this.properties = properties;
    }

    /**
     * 消费严格模式校验器，必须在绑定管理面上下文前拒绝旧或未知世代。
     *
     * @param validator 权威在线世代校验器，不允许为空
     */
    @Autowired(required = false)
    public void setCredentialGenerationValidator(CredentialGenerationValidator validator) {
        this.generationValidator = Objects.requireNonNull(validator, "validator");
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
     * {@inheritDoc}
     */
    @Override
    public void afterPropertiesSet() {
        if (properties.isEnforceResource() && StringUtils.isBlank(properties.getResource())) {
            throw new IllegalStateException(
                    "spark-iam.sdk.resource is required when spark-iam.sdk.enforce-resource=true "
                            + "(target state); set the sdk resource indicator or explicitly switch to "
                            + "observation mode with spark-iam.sdk.enforce-resource=false");
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        String path = requestPath(request);
        String token = bearerToken(request);
        if (token == null) {
            return reject(response, SdkBoundaryReason.MISSING_BEARER, null, path);
        }

        Authorization authorization = authorizationService
                .findByToken(token, AuthorizationTokenType.ACCESS_TOKEN).orElse(null);
        if (authorization == null
                || authorization.accessToken() == null
                || !authorization.accessToken().isActive()) {
            return reject(response, SdkBoundaryReason.TOKEN_INACTIVE, authorization, path);
        }
        if (OAuth2Grant.CLIENT_CREDENTIALS.equals(authorization.grantType())) {
            return reject(response, SdkBoundaryReason.CLIENT_CREDENTIALS_TOKEN, authorization, path);
        }
        AuthenticatedIdentity identity = authorization.identity();
        if (identity == null || identity.principal() == null
                || StringUtils.isBlank(identity.principal().subject())) {
            return reject(response, SdkBoundaryReason.IDENTITY_MISSING, authorization, path);
        }
        String identityTenantId = identity.principal().tenantId();
        if (StringUtils.isBlank(identityTenantId)) {
            return reject(response, SdkBoundaryReason.TENANT_MISSING, authorization, path);
        }
        if (generationValidator != null && !generationValidator.isCurrent(identity)) {
            return reject(response, SdkBoundaryReason.CREDENTIAL_GENERATION_STALE, authorization, path);
        }
        String authorizedResource = authorizedResourceOf(authorization);
        if (properties.isEnforceResource()) {
            if (!properties.getResource().equals(authorizedResource)) {
                return reject(response, SdkBoundaryReason.RESOURCE_MISMATCH, authorization, path);
            }
            String requiredScope = requiredScope(request, path);
            if (!authorization.authorizedScopes().contains(requiredScope)) {
                return reject(response, SdkBoundaryReason.SCOPE_MISSING, authorization, path);
            }
        } else if (!properties.getResource().equals(authorizedResource)) {
            log.warn("SDK resource mismatch observed (enforce-resource=false): clientId={}, userType={}, "
                            + "tenantId={}, path={}, authorizedResource={}, expected={}",
                    authorization.registeredClientId(), userTypeOf(identity), identityTenantId, path,
                    authorizedResource, properties.getResource());
        }

        // 租户只取身份租户：tenantId 请求头被无条件忽略（不读取、不透传）
        Map<String, Object> attributes = new LinkedHashMap<>();
        attributes.put(BaseContextConstants.JWT_TOKEN_HEADER, token);
        attributes.put(BaseContextConstants.JWT_KEY_USER_ID, identity.principal().subject());
        attributes.put(BaseContextConstants.JWT_KEY_ACCOUNT, identity.principal().username());
        attributes.put(BaseContextConstants.JWT_KEY_NAME, identity.principal().displayName());
        attributes.put("userType", userTypeOf(identity));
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

    private boolean reject(HttpServletResponse response, SdkBoundaryReason reason,
                           Authorization authorization, String path) throws IOException {
        String clientId = authorization == null ? null : authorization.registeredClientId();
        String tenantId = null;
        String subject = null;
        String userType = null;
        if (authorization != null && authorization.identity() != null
                && authorization.identity().principal() != null) {
            tenantId = authorization.identity().principal().tenantId();
            subject = authorization.identity().principal().subject();
            userType = userTypeOf(authorization.identity());
        }
        log.warn("SDK API boundary rejected: reason={}, clientId={}, userType={}, tenantId={}, path={}",
                reason, clientId, userType, tenantId, path);
        recordRejection(reason, clientId, tenantId, subject);
        response.sendError(HttpServletResponse.SC_FORBIDDEN);
        return false;
    }

    /**
     * 边界拒绝属辅助审计，best-effort：写入失败只记日志，判定本身已由拦截器 fail-closed 保证。
     */
    private void recordRejection(SdkBoundaryReason reason, String clientId, String tenantId, String subject) {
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
            log.warn("SDK boundary audit record failed (best-effort): reason={}, clientId={}",
                    reason, clientId, exception);
        }
    }

    private String authorizedResourceOf(Authorization authorization) {
        Map<String, Object> attributes = authorization.attributes();
        if (attributes == null) {
            return null;
        }
        Object resource = attributes.get(AuthorizationStorageProjection.AUTHORIZED_RESOURCE);
        return resource instanceof String ? (String) resource : null;
    }

    /**
     * 按方法与路径动作推导所需 scope：GET/HEAD/OPTIONS 与查询类冒号动作按 read，其余按 write。
     */
    private String requiredScope(HttpServletRequest request, String path) {
        String method = request.getMethod() == null ? "" : request.getMethod().toUpperCase(Locale.ROOT);
        if ("GET".equals(method) || "HEAD".equals(method) || "OPTIONS".equals(method)) {
            return properties.getReadScope();
        }
        String action = terminalAction(path);
        return action != null && READ_ACTIONS.contains(action)
                ? properties.getReadScope() : properties.getWriteScope();
    }

    private String terminalAction(String path) {
        if (path == null) {
            return null;
        }
        int slash = path.lastIndexOf('/');
        String segment = slash >= 0 ? path.substring(slash + 1) : path;
        int colon = segment.lastIndexOf(':');
        return colon >= 0 ? segment.substring(colon + 1) : null;
    }

    private String requestPath(HttpServletRequest request) {
        String path = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (path != null && StringUtils.isNotEmpty(contextPath) && path.startsWith(contextPath + "/")) {
            path = path.substring(contextPath.length());
        }
        return path;
    }

    private String userTypeOf(AuthenticatedIdentity identity) {
        return identity.claims() != null
                && identity.claims().get("userType") instanceof String
                ? (String) identity.claims().get("userType") : null;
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
     * SDK 面边界拒绝原因的稳定分类，进入审计 REASON_CODE。
     */
    private enum SdkBoundaryReason {
        /** 缺失 Bearer 凭证。 */
        MISSING_BEARER,
        /** 令牌不存在或未激活。 */
        TOKEN_INACTIVE,
        /** client_credentials 令牌不得代表用户进 SDK 面。 */
        CLIENT_CREDENTIALS_TOKEN,
        /** 令牌缺少可用的身份主体。 */
        IDENTITY_MISSING,
        /** 身份缺少租户归属。 */
        TENANT_MISSING,
        /** 凭证世代过期或未知。 */
        CREDENTIAL_GENERATION_STALE,
        /** authorized_resource 与 sdk resource 不匹配。 */
        RESOURCE_MISMATCH,
        /** 缺少端点所需 scope。 */
        SCOPE_MISSING
    }
}
