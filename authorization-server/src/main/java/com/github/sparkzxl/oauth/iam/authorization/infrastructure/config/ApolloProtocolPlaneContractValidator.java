package com.github.sparkzxl.oauth.iam.authorization.infrastructure.config;

import com.github.sparkzxl.iam.spring.web.server.configuration.AuthorizationServerWebSettings;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 协议面能力启动校验。
 * </p>
 *
 * <p>把部署级能力声明（{@code spark.iam.protocol-plane.*}）与框架实际生效的端点开关
 * （{@code spark-iam.authorization-server.*}）对齐；任一不一致都阻断启动，避免出现"配置说关闭、
 * 端点却仍在发布"或"声明 OIDC 却没有 Discovery"的静默分叉。</p>
 *
 * <p>规则：</p>
 *
 * <ol>
 *   <li>{@code access-token-format} 只支持 {@code jwt}，且 JWT 必须发布 JWKS（否则资源服务器无法验签）；</li>
 *   <li>{@code oidc-enabled=true} 时必须发布 Discovery（OIDC 依赖发现文档）；</li>
 *   <li>{@code issuer} 必须与框架生效 issuer 一致；缺省视为部署错误；</li>
 *   <li>受众策略取值必须是已登记枚举（构造期即校验）。</li>
 * </ol>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-16
 */
@Component
@ConditionalOnProperty(prefix = "spark.iam.protocol-plane", name = "issuer")
public class ApolloProtocolPlaneContractValidator implements InitializingBean {

    private static final String JWT = "jwt";

    private final ApolloProtocolPlaneProperties properties;
    private final ObjectProvider<AuthorizationServerWebSettings> webSettingsProvider;

    /**
     * 创建协议面能力校验器。
     *
     * @param properties  协议面能力配置
     * @param webSettingsProvider 框架生效的 Web 设置（端点能力开关来源）；未装配协议端点时为空
     */
    public ApolloProtocolPlaneContractValidator(ApolloProtocolPlaneProperties properties,
                                                ObjectProvider<AuthorizationServerWebSettings> webSettingsProvider) {
        this.properties = properties;
        this.webSettingsProvider = webSettingsProvider;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void afterPropertiesSet() {
        List<String> errors = new ArrayList<>();
        String tokenFormat = StringUtils.trimToEmpty(properties.getAccessTokenFormat());
        if (!JWT.equalsIgnoreCase(tokenFormat)) {
            errors.add("spark.iam.protocol-plane.access-token-format must be 'jwt' (opaque tokens are not "
                    + "supported in this deployment)");
        }
        if (StringUtils.isBlank(properties.getIssuer())) {
            errors.add("spark.iam.protocol-plane.issuer must be configured with the stable external issuer");
        }
        AuthorizationServerWebSettings webSettings = webSettingsProvider.getIfAvailable();
        if (webSettings != null) {
            // 能力开关只在协议端点实际装配时可校验：未装配时不存在"声明了却不生效"的分叉。
            if (!webSettings.jwksEnabled()) {
                errors.add("spark-iam.authorization-server.jwks-enabled must stay true while access tokens are "
                        + "JWTs: resource servers cannot verify signatures without the public JWKS");
            }
            if (properties.isOidcEnabled() && !webSettings.discoveryEnabled()) {
                errors.add("spark.iam.protocol-plane.oidc-enabled=true requires "
                        + "spark-iam.authorization-server.discovery-enabled=true");
            }
            if (StringUtils.isNotBlank(properties.getIssuer())
                    && StringUtils.isNotBlank(webSettings.issuer())
                    && !properties.getIssuer().equals(webSettings.issuer())) {
                errors.add("spark.iam.protocol-plane.issuer=" + properties.getIssuer()
                        + " must equal spark-iam.authorization-server.issuer=" + webSettings.issuer());
            }
        }
        if (!errors.isEmpty()) {
            throw new IllegalStateException("Protocol plane capability contract violated: " + errors);
        }
    }
}
