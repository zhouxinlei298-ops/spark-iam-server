package com.github.sparkzxl.oauth.iam.authorization.infrastructure.grant;

import com.github.sparkzxl.iam.core.oauth2.ExtensionGrantDescriptor;
import com.github.sparkzxl.iam.core.oauth2.ExtensionGrantIssuancePolicy;
import com.github.sparkzxl.iam.core.oauth2.ExtensionGrantUsage;
import com.github.sparkzxl.iam.core.oauth2.ExtensionOAuth2Grant;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ClientAuthenticationMethods;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;
import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.server.assurance.AcrLevel;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.error.AuthorizationServerException;
import com.github.sparkzxl.iam.server.grant.AuthorizationGrantContext;
import com.github.sparkzxl.iam.server.grant.AuthorizationGrantFlowHandler;
import com.github.sparkzxl.iam.server.grant.AuthorizationGrantFlowResume;
import com.github.sparkzxl.iam.server.grant.AuthorizationGrantFlowStart;
import com.github.sparkzxl.iam.server.grant.ExtensionAuthorizationGrantHandler;
import com.github.sparkzxl.iam.server.token.endpoint.TokenEndpointRequest;
import com.github.sparkzxl.iam.server.token.endpoint.TokenIssuanceResult;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.AuthenticatedIdentitySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.CaIdentityFacade;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.CaIdentityNotFoundException;
import com.github.sparkzxl.oauth.iam.authorization.application.service.LoginAuditApplicationService;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.AuthenticatedIdentitySnapshotMapper;

/**
 * <p>
 * {@code extension_ca} 扩展授权的 Flow 输入适配器。
 * </p>
 *
 * <p>该处理器只在初次请求中验证 CA 参数、解析可信身份并将身份快照作为初始身份交给
 * {@code direct-grant} Flow。浏览器交互不会进入本处理器；该可信证书认证会产出满足强认证等级的通用身份，
 * 所以 MFA 策略不会额外发起验证码交互。会话冻结与 Flow 完成后的签发均由顶层 Token Grant 编排器负责。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-24 16:00:00
 */
public final class ExtensionAuthorizationCaGrantHandler implements ExtensionAuthorizationGrantHandler, AuthorizationGrantFlowHandler {

    static final OAuth2Grant GRANT = ExtensionOAuth2Grant.EXTENSION_CA.grantType();
    public static final ExtensionGrantDescriptor DESCRIPTOR = ExtensionGrantDescriptor.of(
                    GRANT, ExtensionGrantUsage.AUTHORIZATION_SERVER, ExtensionGrantUsage.OAUTH2_CLIENT)
            .withIssuancePolicy(ExtensionGrantIssuancePolicy.accessAndRefreshToken())
            .withDisplayName(ExtensionOAuth2Grant.EXTENSION_CA.displayName());
    private static final String TENANT_ID = "tenant_id";
    private static final String DIRECT_GRANT_FLOW_TYPE = "direct-grant";
    private static final String TRUSTED_CA_ISSUER = "CN";
    private static final DateTimeFormatter CERTIFICATE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final CaIdentityFacade caIdentityFacade;
    private final AuthenticatedIdentitySnapshotMapper identityMapper;
    private final LoginAuditApplicationService loginAuditApplicationService;

    /**
     * 创建 CA 扩展授权的 Flow 输入适配器。
     *
     * @param caIdentityFacade             根据已校验证书信息解析 CA 身份的门面
     * @param loginAuditApplicationService 统一登录审计应用服务
     */
    public ExtensionAuthorizationCaGrantHandler(CaIdentityFacade caIdentityFacade,
                                                LoginAuditApplicationService loginAuditApplicationService) {
        this.caIdentityFacade = caIdentityFacade;
        this.identityMapper = new AuthenticatedIdentitySnapshotMapper();
        this.loginAuditApplicationService = loginAuditApplicationService;
    }

    /**
     * 返回该处理器支持的扩展授权描述。
     *
     * @return CA 扩展授权的描述与签发策略
     */
    @Override
    public ExtensionGrantDescriptor descriptor() {
        return DESCRIPTOR;
    }

    /**
     * 为旧认证 SPI 返回空身份。
     *
     * <p>CA 请求必须经过 Token Endpoint 顶层 Flow，避免直接签发令牌而绕过统一 MFA 保障。</p>
     *
     * @param request Token Endpoint 的扩展授权请求
     * @param client  已完成客户端认证的注册客户端
     * @param scopes  已解析的请求 Scope
     * @return 始终为空，要求调用方经 Token Grant Flow 执行
     */
    @Override
    public Optional<AuthenticatedIdentity> authenticate(TokenEndpointRequest request, RegisteredClient client,
                                                        Set<String> scopes) {
        return Optional.empty();
    }

    /**
     * CA 身份认证不要求 MFA，因此不支持恢复已暂停的交互。
     *
     * @param request Token Endpoint 请求
     * @return 始终为 {@code false}
     */
    @Override
    public boolean isFlowResumeRequest(TokenEndpointRequest request) {
        return false;
    }

    /**
     * 验证 CA 输入并创建首次直接授权 Flow 的受控输入。
     *
     * @param context 已通过客户端认证和 Grant 准入校验的授权上下文
     * @return 直接授权 Flow 的类型和已认证初始身份
     * @throws AuthorizationServerException CA 输入、租户边界或身份校验失败时抛出
     */
    @Override
    public AuthorizationGrantFlowStart start(AuthorizationGrantContext context) {
        TokenEndpointRequest request = context.request();
        String tenantId = tenantId(context.client());
        if (tenantId == null || !hasOnlyInitialInput(request)) {
            throw invalidGrant();
        }
        String subject = request.additionalParameters().get("ca_subject");
        String issuer = request.additionalParameters().get("ca_issuer");
        String serialNumber = request.additionalParameters().get("ca_serial_number");
        LocalDateTime notBefore = parse(request.additionalParameters().get("not_before"));
        LocalDateTime notAfter = parse(request.additionalParameters().get("not_after"));
        if (StringUtils.isAnyBlank(subject, issuer, serialNumber) || notBefore == null || notAfter == null
                || !TRUSTED_CA_ISSUER.equals(issuer)) {
            throw invalidGrant();
        }
        LocalDateTime now = LocalDateTime.now();
        if (!notBefore.isBefore(now) || !notAfter.isAfter(now)) {
            throw invalidGrant();
        }
        AuthenticatedIdentitySnapshot identity;
        try {
            identity = caIdentityFacade.resolve(tenantId, subject, serialNumber, notBefore, notAfter);
        } catch (CaIdentityNotFoundException exception) {
            throw invalidGrant();
        }
        if (!tenantId.equals(identity.getTenantId().getValue())) {
            throw invalidGrant();
        }
        return new AuthorizationGrantFlowStart(DIRECT_GRANT_FLOW_TYPE, Collections.emptyMap(),
                Collections.emptyMap(), withCaAssurance(identityMapper.map(identity)), null);
    }

    /**
     * 拒绝恢复 CA 授权流程。
     *
     * <p>可信 CA 身份无需 MFA 交互，因而不会产生可恢复会话。该方法仅满足 Flow Handler 的统一契约；
     * 正常路由不会调用它。</p>
     *
     * @param context 已通过客户端认证和 Grant 准入校验的授权上下文
     * @return 不返回
     * @throws AuthorizationServerException 始终抛出非法请求错误
     */
    @Override
    public AuthorizationGrantFlowResume resume(AuthorizationGrantContext context) {
        throw new AuthorizationServerException(OAuth2ErrorCodes.INVALID_REQUEST,
                "CA 授权不支持交互恢复");
    }

    /**
     * 在 Flow 建立身份后校验租户、发布登录事件并签发令牌。
     *
     * @param context  当前授权上下文
     * @param identity Flow 已建立的认证身份
     * @param scopes   首次请求解析并冻结在 Flow 会话中的 Scope
     * @return Access Token 与允许时的 Refresh Token
     * @throws AuthorizationServerException 身份租户与客户端租户不一致时抛出
     */
    @Override
    public TokenIssuanceResult complete(AuthorizationGrantContext context, AuthenticatedIdentity identity,
                                        Set<String> scopes) {
        if (!tenantMatches(identity, tenantId(context.client()))) {
            throw invalidGrant();
        }
        String resource = context.issuanceService().resolveResourceIndicator(context.client(),
                context.request().resource());
        TokenIssuanceResult result = TokenIssuanceResult.ofToken(context.issuanceService().issueTokenPair(context.client(), identity,
                GRANT, scopes, DESCRIPTOR.issuancePolicy().refreshTokenEnabled(), resource));
        loginAuditApplicationService.recordCaGrantSuccess(Long.valueOf(identity.principal().subject()),
                identity.principal().tenantId());
        return result;
    }

    private LocalDateTime parse(String value) {
        if (StringUtils.isBlank(value)) {
            return null;
        }
        try {
            return LocalDateTime.parse(value, CERTIFICATE_TIME_FORMATTER);
        } catch (DateTimeParseException exception) {
            return null;
        }
    }

    private boolean hasOnlyInitialInput(TokenEndpointRequest request) {
        if (request == null || StringUtils.isAnyBlank(request.additionalParameters().get("ca_subject"),
                request.additionalParameters().get("ca_issuer"), request.additionalParameters().get("ca_serial_number"),
                request.additionalParameters().get("not_before"), request.additionalParameters().get("not_after"))) {
            return false;
        }
        return request.additionalParameters().size() == 5;
    }

    private boolean tenantMatches(AuthenticatedIdentity identity, String tenantId) {
        return identity != null && identity.principal() != null && tenantId != null
                && tenantId.equals(identity.principal().tenantId());
    }

    /**
     * 将可信 CA 认证结果映射为 Flow 无关的认证保障声明。
     *
     * <p>CA 认证并不伪装为验证码 MFA：AMR 使用 {@code ca} 记录认证方法；ACR 使用平台已定义的
     * 平台已登记的 {@link AcrLevel#MFA_STRONG} 等级 URN，表达该硬件证书身份可满足直接授权中的
     * 高保障要求。等级 URN 由 {@code AcrLevel} 模型统一给出，不再依赖历史 {@code AcrStrength}
     * 枚举，避免两套等级定义漂移。后续 MFA 策略只依据这一通用身份声明判断，不需要识别
     * {@code ca} Grant。</p>
     *
     * @param identity CA 门面解析的可信身份
     * @return 带 CA 认证保障声明的身份
     */
    private AuthenticatedIdentity withCaAssurance(AuthenticatedIdentity identity) {
        Map<String, Object> claims = new LinkedHashMap<String, Object>(identity.claims());
        LinkedHashSet<String> amr = new LinkedHashSet<String>();
        Object existing = claims.get("amr");
        if (existing instanceof Collection) {
            for (Object item : (Collection<?>) existing) {
                if (item != null) {
                    amr.add(String.valueOf(item));
                }
            }
        } else if (existing != null) {
            amr.add(String.valueOf(existing));
        }
        amr.add("ca");
        claims.put("amr", Collections.unmodifiableList(new ArrayList<String>(amr)));
        claims.put("acr", AcrLevel.MFA_STRONG.urn());
        return new AuthenticatedIdentity(identity.principal(), identity.authorities(), identity.authenticatedAt(),
                Collections.unmodifiableMap(claims), identity.credentialGeneration());
    }

    private AuthorizationServerException invalidGrant() {
        return new AuthorizationServerException(OAuth2ErrorCodes.INVALID_GRANT,
                "CA 扩展授权凭证无效");
    }

    private String tenantId(RegisteredClient client) {
        if (client == null
                || !OAuth2ClientAuthenticationMethods.isClientSecretAuthentication(client.clientAuthenticationMethod())) {
            return null;
        }
        Object tenantId = client.attributes().get(TENANT_ID);
        return tenantId instanceof String && StringUtils.isNotBlank((String) tenantId) ? (String) tenantId : null;
    }
}
