package org.apollo.oauth.administration.oauth.infrastructure.config;

import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.shared.contract.application.ApolloClientSpecification;
import org.apollo.oauth.sharedkernel.deployment.DeploymentContract;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * O认证客户端Control配置。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Configuration
public class OAuthClientControlConfiguration {

    /**
     * 装配准入规格：OAuth redirect URI 保留 HTTPS 与回环 HTTP 规则，并允许部署
     * browser-origin 精确匹配的 HTTP 回调以支持 K8s 内网部署。
     *
     * <p>受控放行只对 http 回调生效；browser-origin 为 https 时回调已全部放行，
     * 传 https 值只会形成永不命中的死配置，因此此时传 {@code null}。</p>
     *
     * @param contract 部署地址契约
     * @return 客户端准入规格
     */
    @Bean
    public ApolloClientSpecification apolloClientSpecification(
            DeploymentContract contract,
            @Value("${apollo.authorization-server.allowed-http-redirect-origins:}")
            String allowedHttpRedirectOrigins) {
        List<URI> origins = new ArrayList<>();
        URI browserOrigin = contract.browserOrigin();
        if ("http".equalsIgnoreCase(browserOrigin.getScheme())) {
            origins.add(browserOrigin);
        }
        // 额外受控 HTTP 回调 origin（第三方应用对接），逗号分隔，形如 http://partner.example.com[:port]
        if (StringUtils.isNotBlank(allowedHttpRedirectOrigins)) {
            for (String value : allowedHttpRedirectOrigins.split(",")) {
                String trimmed = value.trim();
                if (StringUtils.isNotBlank(trimmed)) {
                    origins.add(URI.create(trimmed));
                }
            }
        }
        return new ApolloClientSpecification(Collections.unmodifiableList(origins));
    }
}
