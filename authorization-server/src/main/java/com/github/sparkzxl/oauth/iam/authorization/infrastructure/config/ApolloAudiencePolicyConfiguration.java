package com.github.sparkzxl.oauth.iam.authorization.infrastructure.config;

import com.github.sparkzxl.iam.server.token.AuthorizationAudiencePolicy;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * <p>
 * 把部署级受众策略（{@code spark.iam.protocol-plane.audience-policy}）映射为框架端口。
 * </p>
 *
 * <p>{@code required-resource}：未携带 RFC 8707 {@code resource} 时按 {@code invalid_target} 拒绝，
 * 不签发没有受众的 JWT；{@code default-client}：缺省回退 {@code aud=client_id}，资源服务器必须显式接受。
 * 未配置 {@code spark.iam.protocol-plane.issuer} 时不注册该 Bean，落回框架历史行为（带 resource 才写 aud），
 * 保证存量部署零行为变化。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-16
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "spark.iam.protocol-plane", name = "issuer")
public class ApolloAudiencePolicyConfiguration {

    /**
     * 创建受众策略 Bean。
     *
     * @param properties 协议面能力配置
     * @return 受众策略
     */
    @Bean
    @ConditionalOnMissingBean(AuthorizationAudiencePolicy.class)
    public AuthorizationAudiencePolicy authorizationAudiencePolicy(
            ApolloProtocolPlaneProperties properties) {
        return properties.getAudiencePolicy() == ApolloProtocolPlaneProperties.AudiencePolicy.DEFAULT_CLIENT
                ? AuthorizationAudiencePolicy.DEFAULT_CLIENT
                : AuthorizationAudiencePolicy.REQUIRED_RESOURCE;
    }
}
