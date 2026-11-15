package com.github.sparkzxl.oauth.administration.shared.infrastructure.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import com.github.sparkzxl.oauth.administration.shared.domain.model.InteractionFrontendRegistry;
import com.github.sparkzxl.oauth.administration.shared.domain.model.InteractionPage;
import com.github.sparkzxl.oauth.sharedkernel.deployment.DeploymentContract;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 交互页前端登记装配。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-10
 */
@Configuration
@EnableConfigurationProperties(ApolloInteractionFrontendsProperties.class)
public class InteractionFrontendConfiguration {

    /**
     * 装配部署级前端登记表。
     *
     * @param contract   部署契约
     * @param properties 登记配置
     * @return 前端登记表
     */
    @Bean
    public InteractionFrontendRegistry interactionFrontendRegistry(DeploymentContract contract,
                                                                   ApolloInteractionFrontendsProperties properties) {
        List<InteractionFrontendRegistry.Frontend> frontends = new ArrayList<>();
        for (ApolloInteractionFrontendsProperties.Frontend configured : properties.getFrontends()) {
            frontends.add(toFrontend(configured));
        }
        return new InteractionFrontendRegistry(contract, properties.getDefaultAppId(), frontends);
    }

    private InteractionFrontendRegistry.Frontend toFrontend(ApolloInteractionFrontendsProperties.Frontend configured) {
        if (configured == null) {
            return null;
        }
        LinkedHashMap<InteractionPage, String> pages = new LinkedHashMap<>();
        for (ApolloInteractionFrontendsProperties.Page configuredPage : configured.getPages()) {
            if (configuredPage == null) {
                throw new IllegalArgumentException("interaction page mapping is required");
            }
            InteractionPage page = InteractionPage.fromRouteName(configuredPage.getType()).orElseThrow(() ->
                    new IllegalArgumentException("unknown interaction page type: " + configuredPage.getType()));
            if (pages.putIfAbsent(page, configuredPage.getPath()) != null) {
                throw new IllegalArgumentException("duplicate interaction page type: " + configuredPage.getType());
            }
        }
        String status = configured.getStatus() == null ? "" : configured.getStatus().toUpperCase(Locale.ROOT);
        if (!"ACTIVE".equals(status) && !"DRAIN".equals(status)) {
            throw new IllegalArgumentException("interaction frontend status is invalid: appId=" + configured.getAppId()
                    + ", status=" + configured.getStatus());
        }
        return new InteractionFrontendRegistry.Frontend(configured.getAppId(), configured.getOrigin(),
                configured.getBasePath(), configured.getContractVersion(), pages, configured.getErrorPath(),
                "ACTIVE".equals(status));
    }
}
