package com.github.sparkzxl.oauth.administration.platform.infrastructure.config;

import com.github.sparkzxl.iam.flow.blueprint.FlowTypeBlueprintContributor;
import com.github.sparkzxl.iam.oauth2.client.flow.blueprint.OAuth2ClientLoginBlueprintContributor;
import com.github.sparkzxl.iam.oidc.client.flow.blueprint.OidcClientLoginBlueprintContributor;
import com.github.sparkzxl.iam.social.flow.blueprint.SocialLoginBlueprintContributor;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.sso.IamSsoProperties;
import com.github.sparkzxl.oauth.administration.platform.application.blueprint.BrowserFlowBlueprintContributor;
import com.github.sparkzxl.oauth.administration.platform.application.blueprint.DirectGrantFlowBlueprintContributor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * <p>
 * 汇集协议模块和 Apollo 本地的 Flow Blueprint 贡献者。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-05 10:00:00
 */
@Configuration
public class FlowBlueprintConfiguration {

    /**
     * browser流程蓝图贡献者。
     *
     * @param ssoProperties SSO配置
     * @return 处理结果
     */
    @Bean
    public FlowTypeBlueprintContributor browserFlowBlueprintContributor(IamSsoProperties ssoProperties) {
        return new BrowserFlowBlueprintContributor(ssoProperties.isEnabled());
    }

    /**
     * direct授权许可流程蓝图贡献者。
     *
     * @return 处理结果
     */
    @Bean
    public FlowTypeBlueprintContributor directGrantFlowBlueprintContributor() {
        return new DirectGrantFlowBlueprintContributor();
    }

    /**
     * OAuth2客户端登录蓝图贡献者。
     *
     * @return 处理结果
     */
    @Bean
    public FlowTypeBlueprintContributor oauth2ClientLoginBlueprintContributor() {
        return new OAuth2ClientLoginBlueprintContributor();
    }

    /**
     * OIDC客户端登录蓝图贡献者。
     *
     * @return 处理结果
     */
    @Bean
    public FlowTypeBlueprintContributor oidcClientLoginBlueprintContributor() {
        return new OidcClientLoginBlueprintContributor();
    }

    /**
     * 社交登录蓝图贡献者。
     *
     * @return 处理结果
     */
    @Bean
    public FlowTypeBlueprintContributor socialLoginBlueprintContributor() {
        return new SocialLoginBlueprintContributor();
    }
}
