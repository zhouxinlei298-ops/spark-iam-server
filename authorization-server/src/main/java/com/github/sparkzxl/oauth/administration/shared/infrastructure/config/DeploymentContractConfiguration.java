package com.github.sparkzxl.oauth.administration.shared.infrastructure.config;

import com.github.sparkzxl.iam.spring.boot.autoconfigure.server.IamAuthorizationServerProperties;
import com.github.sparkzxl.oauth.administration.shared.domain.model.DeploymentIssuerAddresses;
import com.github.sparkzxl.oauth.sharedkernel.deployment.DeploymentContract;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.URI;
import com.github.sparkzxl.oauth.administration.shared.domain.model.InteractionFrontendRegistry;

/**
 * <p>部署契约与派生只读视图装配。</p>
 *
 * <p>所有旧地址来源都在本装配点收敛：issuer view 与 BFF 消费点只能通过
 * {@link DeploymentContract} 获得 browser origin、issuer 和 internal base URI。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-10
 */
@Configuration
@EnableConfigurationProperties(ApolloDeploymentProperties.class)
public class DeploymentContractConfiguration {

    /**
     * 装配部署契约。
     *
     * @param properties     部署地址配置
     * @param properties      部署地址配置
     * @return 部署契约
     */
    @Bean
    public DeploymentContract deploymentContract(ApolloDeploymentProperties properties) {
        return new DeploymentContract(
                value(properties.getBrowserOrigin(), "browser-origin"),
                value(properties.getInternalBaseUri(), "internal-base-uri"),
                value(properties.getIssuer(), "issuer"));
    }

    /**
     * 从部署契约装配 issuer 只读视图。
     *
     * @param contract         部署契约
     * @param serverProperties SparkIAM 授权服务器配置
     * @return issuer 只读视图
     */
    @Bean
    public DeploymentIssuerAddresses deploymentIssuerAddresses(DeploymentContract contract,
                                                               IamAuthorizationServerProperties serverProperties) {
        return new DeploymentIssuerAddresses(contract, serverProperties.getIssuer());
    }

    private static String value(URI value, String name) {
        if (value == null) {
            throw new IllegalStateException(name + " is not configured");
        }
        return value.toString();
    }
}
