package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.iam.core.oauth2.ExtensionOAuth2Grant;
import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;
import com.github.sparkzxl.iam.core.oauth2.OAuth2PkceMethods;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ResponseTypes;
import com.github.sparkzxl.iam.core.oauth2.OidcScopes;
import com.github.sparkzxl.iam.spring.web.server.configuration.AuthorizationServerEndpointSettings;
import com.github.sparkzxl.iam.spring.web.server.configuration.AuthorizationServerWebSettings;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;

import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationEndpointVO;
import com.github.sparkzxl.oauth.administration.oauth.domain.model.ClientSecretHashes;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClient;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientSecret;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationMfa;
import com.github.sparkzxl.oauth.administration.shared.contract.application.AppTypeEnum;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.ProtocolEnum;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantFrontendBindingQuery;
import com.github.sparkzxl.oauth.administration.shared.domain.model.InteractionFrontendRegistry;
import com.github.sparkzxl.oauth.administration.shared.domain.model.InteractionPage;
import com.github.sparkzxl.oauth.administration.shared.domain.model.TenantSlug;
import com.github.sparkzxl.oauth.sharedkernel.mfa.MfaSceneEnum;
import org.springframework.stereotype.Service;
/**
 * 应用Provisioning策略。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Service
public class ApplicationProvisioningPolicy {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final String PUBLIC_GRANT_TYPES = OAuth2Grant.AUTHORIZATION_CODE.value();
    /**
     * server 应用默认授权方式：不含 client_credentials，也不含 authorization_code。
     *
     * <p>不含授权码意味着不写回调字段；管理员需要浏览器回调时在客户端配置中按需勾选授权码。</p>
     *
     * <p>Password Grant（{@code extension_password}）是 AGENTS.md 约束下隔离的迁移兼容能力，
     * 不得用于新客户端（0008-F-1 裁决，2026-12-13）：自本次起新建 SERVER 应用默认授予不再写入，
     * 存量使用方按 018 计划「存量 Password Grant 白名单」登记并由用户裁决保留/清理；
     * 历史默认值 {@code refresh_token extension_password extension_ca} 仅作为 0002 迁移口径的
     * 存量基线保留在库内数据中。</p>
     */
    private static final String SERVER_GRANT_TYPES = String.join(" ",
            OAuth2Grant.REFRESH_TOKEN.value(),
            ExtensionOAuth2Grant.EXTENSION_CA.value());

    private final AuthorizationServerWebSettings webSettings;
    private final TenantFrontendBindingQuery frontendBindingQuery;
    private final InteractionFrontendRegistry frontendRegistry;

    /**
     * 创建应用注册默认值策略
     *
     * @param webSettings    SparkIAM 授权服务器 web settings（对外 issuer 与端点）
     * @param frontendBindingQuery 租户前端绑定查询
     * @param frontendRegistry     前端登记表
     */
    public ApplicationProvisioningPolicy(AuthorizationServerWebSettings webSettings,
                                         TenantFrontendBindingQuery frontendBindingQuery,
                                         InteractionFrontendRegistry frontendRegistry) {
        this.webSettings = webSettings;
        this.frontendBindingQuery = frontendBindingQuery;
        this.frontendRegistry = frontendRegistry;
    }

    /**
     * 应用密钥。
     *
     * @param application 应用参数
     * @return 字符串结果
     */
    public String appSecret(Application application) {
        return isServerApplication(application) ? secureSecret() : null;
    }

    /**
     * 默认客户端。
     *
     * @param application 应用参数
     * @return 处理结果
     */
    public ApplicationClient defaultClient(Application application) {
        ApplicationClient applicationClient = new ApplicationClient();
        applicationClient.setAppId(application.getAppId());
        applicationClient.setProtocol(ProtocolEnum.OIDC.getValue());
        boolean authorizationCode = defaultGrantTypes(application).contains(OAuth2Grant.AUTHORIZATION_CODE.value());
        applicationClient.setRedirectUri(StringUtils.EMPTY);
        applicationClient.setLogoutRedirectUri(StringUtils.EMPTY);
        applicationClient.setAvailable(Boolean.TRUE);
        applicationClient.setDescription(application.getDescribe());
        applicationClient.setResponseTypeCode(authorizationCode ? OAuth2ResponseTypes.CODE : StringUtils.EMPTY);
        applicationClient.setResponseTypes(authorizationCode ? OAuth2ResponseTypes.CODE : StringUtils.EMPTY);
        applicationClient.setAutoApprove(Boolean.FALSE);
        if (isServerApplication(application)) {
            applicationClient.setScopes(String.join(" ", OidcScopes.OPENID, OidcScopes.PROFILE));
            applicationClient.setGrantTypes(SERVER_GRANT_TYPES);
            applicationClient.setEnablePkce(Boolean.FALSE);
            applicationClient.setCodeChallengeMethod(null);
        } else {
            applicationClient.setScopes(String.join(" ", OidcScopes.OPENID, OidcScopes.PROFILE,
                    OidcScopes.EMAIL, OidcScopes.PHONE));
            applicationClient.setGrantTypes(PUBLIC_GRANT_TYPES);
            applicationClient.setEnablePkce(Boolean.TRUE);
            applicationClient.setCodeChallengeMethod(OAuth2PkceMethods.S256);
        }
        return applicationClient;
    }

    /**
     * 计算应用类型对应的默认授权方式集合。
     *
     * @param application 应用
     * @return 小写的默认授权方式集合
     */
    private Set<String> defaultGrantTypes(Application application) {
        return new LinkedHashSet<>(Arrays.asList(
                (isServerApplication(application) ? SERVER_GRANT_TYPES : PUBLIC_GRANT_TYPES).split("\\s+")));
    }

    /**
     * 派生应用端点展示契约。
     *
     * <p>应用端点信息没有独立持久化状态：协议端点由 SparkIAM web settings 的 issuer 与端点路径派生，
     * 租户认证页面由 {@link #tenantPageUrl(String, String)} 按部署主域派生。管理端只读展示，
     * 不落库也不接受自由编辑，从根上消除「库内副本与运行期配置漂移」。</p>
     *
     * @param application 应用
     * @return 端点展示对象
     */
    public ApplicationEndpointVO defaultEndpoint(Application application) {
        if (application == null || StringUtils.isBlank(application.getAppId())
                || StringUtils.isBlank(application.getTenantId())) {
            throw new IllegalArgumentException("Application and its trusted tenant are required");
        }
        String tenantId = application.getTenantId().trim();
        if (!TenantSlug.isValid(tenantId)) {
            throw new IllegalArgumentException("Application tenant is not a public tenant slug");
        }
        String issuer = issuer();
        AuthorizationServerEndpointSettings endpoints = endpoints();
        return new ApplicationEndpointVO()
                .setAppId(application.getAppId())
                .setTenantId(tenantId)
                .setIssuer(issuer)
                .setLoginUrl(tenantPageUrl(tenantId, "login"))
                .setRegisterUrl(tenantPageUrl(tenantId, "register"))
                .setForgotPasswordUrl(tenantPageUrl(tenantId, "forgot-password"))
                .setConsentUrl(tenantPageUrl(tenantId, "consent"))
                .setAuthorizationUrl(url(issuer, endpoints.authorize()))
                .setUserinfoUrl(url(issuer, endpoints.userInfo()))
                .setDiscoveryUrl(url(issuer, endpoints.discovery()))
                .setLogoutUrl(url(issuer, endpoints.logout()))
                .setTokenUrl(url(issuer, endpoints.token()))
                .setJwksUrl(url(issuer, endpoints.jwks()))
                .setRevokeTokenUrl(url(issuer, endpoints.revocation()))
                .setStatus(Boolean.TRUE);
    }

    /**
     * 生成受控的租户认证页面地址。
     *
     * @param tenantId 租户标识
     * @param page     页面名称
     * @return 租户认证页面地址
     */
    public String tenantPageUrl(String tenantId, String page) {
        if (!TenantSlug.isValid(tenantId)) {
            throw new IllegalArgumentException("Application tenant is not a public tenant slug");
        }
        InteractionPage interactionPage = InteractionPage.fromRouteName(page).orElse(null);
        if (interactionPage == null) {
            throw new IllegalArgumentException("Unsupported tenant authentication page");
        }
        return frontendRegistry.pageUrl(
                frontendBindingQuery.find(tenantId, page).orElse(null), tenantId, interactionPage).toASCIIString();
    }

    /**
     * 默认MFA。
     *
     * @param appId 应用ID
     * @return 结果列表，无匹配记录时为空
     */
    public List<ApplicationMfa> defaultMfa(String appId) {
        List<ApplicationMfa> applicationMfas = new ArrayList<>();
        for (MfaSceneEnum sceneEnum : MfaSceneEnum.values()) {
            ApplicationMfa applicationMfa = new ApplicationMfa();
            applicationMfa.setAppId(appId);
            applicationMfa.setScene(sceneEnum.getCode());
            applicationMfa.setEnabled(Boolean.FALSE);
            applicationMfas.add(applicationMfa);
        }
        return applicationMfas;
    }

    /**
     * 默认作用域编码。
     *
     * @param applicationClient 应用客户端参数
     * @return 结果列表，无匹配记录时为空
     */
    public Set<String> defaultScopeCodes(ApplicationClient applicationClient) {
        if (applicationClient == null || StringUtils.isBlank(applicationClient.getScopes())) {
            return Collections.emptySet();
        }
        Set<String> scopes = new LinkedHashSet<>();
        for (String scope : applicationClient.getScopes().split("[\\s,]+")) {
            if (StringUtils.isNotBlank(scope)) {
                scopes.add(scope.trim());
            }
        }
        return scopes;
    }

    /**
     * 默认客户端密钥。
     *
     * @param application 应用参数
     * @return 处理结果
     */
    public ApplicationClientSecret defaultClientSecret(Application application) {
        if (!isServerApplication(application) || StringUtils.isBlank(application.getAppSecret())) {
            return null;
        }
        String secret = application.getAppSecret();
        LocalDateTime issuedAt = LocalDateTime.now();
        // 默认有效期 180 天：与密钥读取侧锚点口径一致（issued_at + 180d = expires_at，见
        // 0017-client-secret-expiry-stagger 迁移注释）；expires_at 列 NOT NULL，缺失即建应用失败。
        return new ApplicationClientSecret()
                .setTenantId(application.getTenantId())
                .setAppId(application.getAppId())
                .setSecretHash(sha256Verifier(secret))
                .setSecretHint(secret.substring(Math.max(0, secret.length() - 4)))
                .setStatus("ACTIVE")
                .setIssuedAt(issuedAt)
                .setExpiresAt(issuedAt.plusDays(180));
    }

    private boolean isServerApplication(Application application) {
        return application != null && AppTypeEnum.SERVER.getCode().equalsIgnoreCase(application.getAppType());
    }

    private String issuer() {
        String issuer = StringUtils.removeEnd(
                StringUtils.defaultIfBlank(webSettings.issuer(), null), "/");
        ArgumentAssert.notBlank(issuer, "SparkIAM issuer不能为空");
        return issuer;
    }

    private AuthorizationServerEndpointSettings endpoints() {
        return webSettings.endpoints();
    }

    private String url(String issuer, String path) {
        String normalizedPath = StringUtils.defaultIfBlank(path, "");
        if (!normalizedPath.startsWith("/")) {
            normalizedPath = "/" + normalizedPath;
        }
        return issuer + normalizedPath;
    }

    private String secureSecret() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /**
     * 计算客户端密钥哈希；格式由 {@link ClientSecretHashes} 唯一定义，与轮换签发保持逐字节一致。
     *
     * @param value 密钥明文
     * @return {@code {sha256}} 前缀的小写十六进制摘要
     */
    private String sha256Verifier(String value) {
        return ClientSecretHashes.sha256(value);
    }
}
