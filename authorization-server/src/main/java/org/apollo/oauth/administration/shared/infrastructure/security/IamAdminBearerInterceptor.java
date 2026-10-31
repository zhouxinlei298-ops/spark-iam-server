package org.apollo.oauth.administration.shared.infrastructure.security;

import com.github.sparkzxl.core.constant.BaseContextConstants;
import com.github.sparkzxl.iam.core.user.CredentialGenerationValidator;
import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextManager;
import com.github.sparkzxl.iam.core.context.OauthContextScope;
import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.server.token.Authorization;
import com.github.sparkzxl.iam.server.token.AuthorizationService;
import com.github.sparkzxl.iam.server.token.AuthorizationTokenType;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.iam.shared.context.ApolloOauthContextBinder;
import org.apollo.oauth.sharedkernel.oauth.OauthConstant;
import org.apollo.oauth.sharedkernel.security.AdminIdentityContextAttributes;
import org.apollo.oauth.sharedkernel.security.SelfServiceTenantPolicy;
import org.apollo.oauth.sharedkernel.security.TenantContextSignature;
import org.apollo.security.keyring.api.BffTenantContextSigner;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Pure Bearer boundary for the Administration management API ({@code /admin/**}).
 *
 * <p>It only accepts an {@code Authorization: Bearer} header. The Web BFF forwards a
 * /**
 * SparkIam管理Bearer拦截器。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class IamAdminBearerInterceptor implements HandlerInterceptor {

    private static final String AUTHORIZATION = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";
    private static final String CONTEXT_SCOPE_ATTRIBUTE = IamAdminBearerInterceptor.class.getName() + ".contextScope";

    private final AuthorizationService authorizationService;
    private final OauthContextManager oauthContextManager;
    private final BffTenantContextSigner tenantContextSigner;
    private CredentialGenerationValidator generationValidator;

    /**
     * 构造器。
     *
     * @param authorizationService 授权服务参数
     * @param oauthContextManager  OAuth上下文Manager参数
     * @param tenantContextSigner  租户上下文Signer参数
     */
    public IamAdminBearerInterceptor(AuthorizationService authorizationService,
                                     OauthContextManager oauthContextManager,
                                     BffTenantContextSigner tenantContextSigner) {
        this.authorizationService = authorizationService;
        this.oauthContextManager = oauthContextManager;
        this.tenantContextSigner = tenantContextSigner;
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
     * {@inheritDoc}
     */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        String token = bearerToken(request);
        if (token == null) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return false;
        }

        Authorization authorization = authorizationService
                .findByToken(token, AuthorizationTokenType.ACCESS_TOKEN).orElse(null);
        if (authorization == null
                || authorization.accessToken() == null
                || !authorization.accessToken().isActive()) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return false;
        }
        if (OAuth2Grant.CLIENT_CREDENTIALS.equals(authorization.grantType())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return false;
        }
        AuthenticatedIdentity identity = authorization.identity();
        if (identity == null || identity.principal() == null
                || StringUtils.isBlank(identity.principal().subject())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return false;
        }
        String registeredClientId = authorization.registeredClientId();
        String actorTenantId = identity.principal().tenantId();
        if (StringUtils.isBlank(actorTenantId)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return false;
        }
        if (generationValidator != null && !generationValidator.isCurrent(identity)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return false;
        }
        String effectiveTenantId = effectiveTenantId(request, token, registeredClientId, actorTenantId);
        if (StringUtils.isBlank(effectiveTenantId)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return false;
        }
        Map<String, Object> attributes = new LinkedHashMap<>();
        attributes.put(BaseContextConstants.JWT_TOKEN_HEADER, token);
        attributes.put(BaseContextConstants.JWT_KEY_USER_ID, identity.principal().subject());
        attributes.put(BaseContextConstants.JWT_KEY_ACCOUNT, identity.principal().username());
        attributes.put(BaseContextConstants.JWT_KEY_NAME, identity.principal().displayName());
        attributes.put("userType", identity.claims() != null ? identity.claims().get("userType") : null);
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

    private String bearerToken(HttpServletRequest request) {
        String value = request.getHeader(AUTHORIZATION);
        if (StringUtils.isBlank(value) || value.length() <= BEARER_PREFIX.length()
                || !value.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
            return null;
        }
        String token = value.substring(BEARER_PREFIX.length()).trim();
        return StringUtils.isBlank(token) ? null : token;
    }

    private String effectiveTenantId(HttpServletRequest request, String bearerToken,
                                     String registeredClientId, String actorTenantId) {
        String path = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (path != null && StringUtils.isNotEmpty(contextPath) && path.startsWith(contextPath + "/")) {
            path = path.substring(contextPath.length());
        }
        if (SelfServiceTenantPolicy.usesIdentityTenant(path)) {
            return actorTenantId;
        }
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
}
