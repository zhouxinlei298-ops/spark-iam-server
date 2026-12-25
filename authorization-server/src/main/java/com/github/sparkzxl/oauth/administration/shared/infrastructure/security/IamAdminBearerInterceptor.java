package com.github.sparkzxl.oauth.administration.shared.infrastructure.security;

import com.github.sparkzxl.core.constant.BaseContextConstants;
import com.github.sparkzxl.iam.core.audit.IamAuditAttribute;
import com.github.sparkzxl.iam.core.audit.IamAuditEvent;
import com.github.sparkzxl.iam.core.audit.IamAuditEventPublisher;
import com.github.sparkzxl.iam.core.audit.IamAuditEventResult;
import com.github.sparkzxl.iam.core.audit.IamAuditEventType;
import com.github.sparkzxl.iam.core.user.CredentialGenerationValidator;
import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextManager;
import com.github.sparkzxl.iam.core.context.OauthContextScope;
import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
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
import com.github.sparkzxl.oauth.bootstrap.config.AdminBoundaryProperties;
import com.github.sparkzxl.oauth.sharedkernel.oauth.OauthConstant;
import com.github.sparkzxl.oauth.sharedkernel.security.AdminIdentityContextAttributes;
import com.github.sparkzxl.oauth.sharedkernel.security.TenantContextSignature;
import com.github.sparkzxl.security.keyring.api.BffTenantContextSigner;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Pure Bearer boundary for the Administration management API ({@code /admin/**}).
 *
 * <p>It only accepts an {@code Authorization: Bearer} header. The Web BFF forwards a
 * session-bound human token; direct operator scripts must hold an equally bound token.
 * A-01（2026-11-05）起为 console 唯一调用边界：令牌 {@code authorized_resource} 必须命中
 * {@code spark-iam.admin-boundary.console-resource}，携带路由所需 scope（read/write；
 * {@code /admin/platform/**} 另需 platform scope 且绑定租户为 master），主体
 * {@code userType=master}。旧令牌（无 resource）一律 403，不设迁移例外。
 * 挂入同一拦截器的三个历史裸前缀随 console 边界同判（遗留维护面统一收口）。</p>
 *
 * <p>拒绝一律 fail-closed（403）并出 {@code ADMIN_BOUNDARY_REJECTED} 审计
 * （clientId/租户/主体 + REASON_CODE）与含 path 的 WARN 日志。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
@EnableConfigurationProperties(AdminBoundaryProperties.class)
public class IamAdminBearerInterceptor implements HandlerInterceptor, InitializingBean {

    private static final Logger log = LoggerFactory.getLogger(IamAdminBearerInterceptor.class);

    private static final String AUTHORIZATION = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";
    private static final String CONTEXT_SCOPE_ATTRIBUTE = IamAdminBearerInterceptor.class.getName() + ".contextScope";
    private static final String MASTER_USER_TYPE = "master";
    private static final String POLICY_ID = "admin.boundary";
    private static final String PLATFORM_PATH_PREFIX = "/admin/platform/";

    /**
     * 宿主定义的稳定审计事件类型：console 边界拒绝属宿主登记的访问决策，不进框架常量表。
     */
    private static final IamAuditEventType EVENT_TYPE = IamAuditEventType.of("ADMIN_BOUNDARY_REJECTED");

    /**
     * 查询动作前缀（0011 A-01 教训：{@code POST /page}、{@code GET getById} 是读语义，
     * 不能按 HTTP 方法误判为写）；未登记动作按写 fail-closed。
     */
    private static final Set<String> READ_ACTION_PREFIXES = new HashSet<>(Arrays.asList(
            "get", "list", "query", "find", "search", "page", "tree", "count", "export", "routers", "by"));

    private final AuthorizationService authorizationService;
    private final OauthContextManager oauthContextManager;
    private final BffTenantContextSigner tenantContextSigner;
    private final AdminBoundaryProperties properties;
    private IamAuditEventPublisher auditEventPublisher = IamAuditEventPublisher.NO_OP;
    private CredentialGenerationValidator generationValidator;

    /**
     * 构造器。
     *
     * @param authorizationService 授权服务参数
     * @param oauthContextManager  OAuth上下文Manager参数
     * @param tenantContextSigner  租户上下文Signer参数
     * @param properties           console 边界配置参数
     */
    public IamAdminBearerInterceptor(AuthorizationService authorizationService,
                                     OauthContextManager oauthContextManager,
                                     BffTenantContextSigner tenantContextSigner,
                                     AdminBoundaryProperties properties) {
        this.authorizationService = authorizationService;
        this.oauthContextManager = oauthContextManager;
        this.tenantContextSigner = tenantContextSigner;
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
        if (StringUtils.isBlank(properties.getConsoleResource())) {
            throw new IllegalStateException(
                    "spark-iam.admin-boundary.console-resource is required (A-01 target state): "
                            + "the console boundary must not run as pass-through; configure the console "
                            + "resource indicator before serving /admin/**");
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
            return reject(response, AdminBoundaryReason.MISSING_BEARER, null, path);
        }

        Authorization authorization = authorizationService
                .findByToken(token, AuthorizationTokenType.ACCESS_TOKEN).orElse(null);
        if (authorization == null
                || authorization.accessToken() == null
                || !authorization.accessToken().isActive()) {
            return reject(response, AdminBoundaryReason.TOKEN_INACTIVE, authorization, path);
        }
        if (OAuth2Grant.CLIENT_CREDENTIALS.equals(authorization.grantType())) {
            return reject(response, AdminBoundaryReason.CLIENT_CREDENTIALS_TOKEN, authorization, path);
        }
        AuthenticatedIdentity identity = authorization.identity();
        if (identity == null || identity.principal() == null
                || StringUtils.isBlank(identity.principal().subject())) {
            return reject(response, AdminBoundaryReason.IDENTITY_MISSING, authorization, path);
        }
        String actorTenantId = identity.principal().tenantId();
        if (StringUtils.isBlank(actorTenantId)) {
            return reject(response, AdminBoundaryReason.TENANT_MISSING, authorization, path);
        }
        if (generationValidator != null && !generationValidator.isCurrent(identity)) {
            return reject(response, AdminBoundaryReason.CREDENTIAL_GENERATION_STALE, authorization, path);
        }
        String registeredClientId = authorization.registeredClientId();

        // —— A-01 console 授权判定链（在绑定租户上下文之前 fail-closed）——
        // 无迁移例外：resource 必须命中 console resource（一次性正确绑定，不留旧令牌通道）
        if (!properties.getConsoleResource().equals(authorizedResourceOf(authorization))) {
            return reject(response, AdminBoundaryReason.RESOURCE_MISMATCH, authorization, path);
        }
        if (!isMasterUser(identity)) {
            return reject(response, AdminBoundaryReason.NOT_MASTER_USER, authorization, path);
        }
        String requiredScope = requiredScope(request, path);
        if (!authorization.authorizedScopes().contains(requiredScope)) {
            return reject(response, AdminBoundaryReason.SCOPE_MISSING, authorization, path);
        }
        if (isPlatformPath(path) && properties.getPlatformScope() != null
                && !authorization.authorizedScopes().contains(properties.getPlatformScope())) {
            return reject(response, AdminBoundaryReason.PLATFORM_SCOPE_MISSING, authorization, path);
        }

        String effectiveTenantId = effectiveTenantId(request, token, registeredClientId, actorTenantId);
        if (StringUtils.isBlank(effectiveTenantId)) {
            return reject(response, AdminBoundaryReason.TENANT_MISSING, authorization, path);
        }
        // 设计口径：平台路径限定「管理员租户（身份租户=master）下的 userType=master 用户」；
        // 工作租户（effectiveTenantId）只决定上下文与数据范围，不阻止平台路径访问。
        if (isPlatformPath(path) && !OauthConstant.APP_ID_MASTER.equals(actorTenantId)) {
            return reject(response, AdminBoundaryReason.PLATFORM_PATH_NON_MASTER_TENANT, authorization, path);
        }
        Map<String, Object> attributes = new LinkedHashMap<>();
        attributes.put(BaseContextConstants.JWT_TOKEN_HEADER, token);
        attributes.put(BaseContextConstants.JWT_KEY_USER_ID, identity.principal().subject());
        attributes.put(BaseContextConstants.JWT_KEY_ACCOUNT, identity.principal().username());
        attributes.put(BaseContextConstants.JWT_KEY_NAME, identity.principal().displayName());
        attributes.put("userType", userTypeOf(identity));
        attributes.put(AdminIdentityContextAttributes.IDENTITY, identity);
        OauthContext oauthContext = OauthContext.of(registeredClientId, OauthContext.Source.ADMIN_BEARER)
                .withTenantId(TenantId.of(effectiveTenantId))
                .withAttribute("actorTenantId", actorTenantId)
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

    private boolean reject(HttpServletResponse response, AdminBoundaryReason reason,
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
        String authorizedResource = authorization == null ? null : authorizedResourceOf(authorization);
        log.warn("Admin console boundary rejected: reason={}, clientId={}, userType={}, tenantId={}, path={}, "
                        + "authorizedResource={}, expectedConsoleResource={}",
                reason, clientId, userType, tenantId, path, authorizedResource,
                properties.getConsoleResource());
        recordRejection(reason, clientId, tenantId, subject);
        response.sendError(HttpServletResponse.SC_FORBIDDEN);
        return false;
    }

    /**
     * 边界拒绝属辅助审计，best-effort：写入失败只记日志，判定本身已由拦截器 fail-closed 保证。
     */
    private void recordRejection(AdminBoundaryReason reason, String clientId, String tenantId, String subject) {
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
            log.warn("Admin boundary audit record failed (best-effort): reason={}, clientId={}",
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

    private boolean isMasterUser(AuthenticatedIdentity identity) {
        return MASTER_USER_TYPE.equals(userTypeOf(identity));
    }

    private String userTypeOf(AuthenticatedIdentity identity) {
        return identity.claims() != null
                && identity.claims().get("userType") instanceof String
                ? (String) identity.claims().get("userType") : null;
    }

    private boolean isPlatformPath(String path) {
        return path != null && path.startsWith(PLATFORM_PATH_PREFIX);
    }

    /**
     * 按方法与路径动作推导所需 scope：GET/HEAD/OPTIONS 与查询类动作前缀按 read，
     * 其余按 write（fail-closed）。
     */
    private String requiredScope(HttpServletRequest request, String path) {
        String method = request.getMethod() == null ? "" : request.getMethod().toUpperCase(Locale.ROOT);
        if (HttpMethod.GET.matches(method) || HttpMethod.HEAD.matches(method)
                || HttpMethod.OPTIONS.matches(method)) {
            return properties.getReadScope();
        }
        String action = terminalAction(path);
        boolean read = action != null && READ_ACTION_PREFIXES.stream().anyMatch(action::startsWith);
        return read ? properties.getReadScope() : properties.getWriteScope();
    }

    private String terminalAction(String path) {
        if (path == null) {
            return null;
        }
        int slash = path.lastIndexOf('/');
        return slash >= 0 ? path.substring(slash + 1) : path;
    }

    private String requestPath(HttpServletRequest request) {
        String path = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (path != null && StringUtils.isNotEmpty(contextPath) && path.startsWith(contextPath + "/")) {
            path = path.substring(contextPath.length());
        }
        return path;
    }

    private String effectiveTenantId(HttpServletRequest request, String bearerToken,
                                     String registeredClientId, String actorTenantId) {
        // 工作租户只能来自 master 客户端的签名 BFF 头（U5：自服务已迁出，无身份租户直通分支）
        String source = request.getHeader(TenantContextSignature.SOURCE_HEADER);
        String requestedTenantId = request.getHeader(BaseContextConstants.TENANT_ID);
        String timestamp = request.getHeader(TenantContextSignature.TIMESTAMP_HEADER);
        String signature = request.getHeader(TenantContextSignature.SIGNATURE_HEADER);
        if (OauthConstant.APP_ID_MASTER.equals(registeredClientId)
                && TenantContextSignature.APOLLO_USER_WEB_ADMIN_SOURCE.equals(source)
                && isCurrentBffSignature(source, requestedTenantId, timestamp, bearerToken, signature)) {
            return requestedTenantId;
        }
        return actorTenantId;
    }

    private boolean isCurrentBffSignature(String source, String tenantId, String timestamp, String bearerToken,
                                          String signature) {
        if (!tenantContextSigner.verify(source, tenantId, timestamp, bearerToken,
                signature)) {
            return false;
        }
        try {
            long issuedAt = Long.parseLong(timestamp);
            return Math.abs(System.currentTimeMillis() - issuedAt) <= 60_000L;
        } catch (NumberFormatException exception) {
            return false;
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
     * Console 边界拒绝原因的稳定分类，进入审计 REASON_CODE。
     */
    private enum AdminBoundaryReason {
        /** 缺失 Bearer 凭证。 */
        MISSING_BEARER,
        /** 令牌不存在或未激活。 */
        TOKEN_INACTIVE,
        /** client_credentials 令牌不得进管理面。 */
        CLIENT_CREDENTIALS_TOKEN,
        /** 令牌缺少可用的身份主体。 */
        IDENTITY_MISSING,
        /** 身份缺少租户归属。 */
        TENANT_MISSING,
        /** 凭证世代过期或未知。 */
        CREDENTIAL_GENERATION_STALE,
        /** authorized_resource 与 console resource 不匹配（含无 resource 旧令牌）。 */
        RESOURCE_MISMATCH,
        /** 主体 userType 非 master。 */
        NOT_MASTER_USER,
        /** 缺少端点所需 read/write scope。 */
        SCOPE_MISSING,
        /** 平台路径缺少 iam.admin.platform scope。 */
        PLATFORM_SCOPE_MISSING,
        /** 平台路径绑定租户非 master。 */
        PLATFORM_PATH_NON_MASTER_TENANT
    }
}
