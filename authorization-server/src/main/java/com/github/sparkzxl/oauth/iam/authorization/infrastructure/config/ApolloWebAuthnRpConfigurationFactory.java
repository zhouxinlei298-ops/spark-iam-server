package com.github.sparkzxl.oauth.iam.authorization.infrastructure.config;

import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.webauthn.WebAuthnPolicyResolver;
import com.github.sparkzxl.iam.webauthn.WebAuthnRpConfiguration;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantPasskeyRpConfigurationQuery;
import com.github.sparkzxl.oauth.iam.authorization.application.port.PasskeyRegistrationPolicy;
import com.github.sparkzxl.oauth.iam.authorization.application.port.WebAuthnRelyingPartyPort;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * <p>
 * 装配数据库驱动的 RP 解析器。
 * </p>
 * <p>
 * RP 配置以 {@code tenant_passkey_config} 为唯一来源（Nacos {@code spark-iam.passkey.clients}
 * 已退役）：查询走缓存与可信域校验，缺失、未启用或非法取值一律 fail-closed。本类保留
 * {@code @ConditionalOnMissingBean} 扩展位，部署仍可覆盖解析器实现。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 20:40:00
 */
@Configuration
@EnableConfigurationProperties(ApolloWebAuthnRpProperties.class)
public class ApolloWebAuthnRpConfigurationFactory {

    /**
     * 创建租户客户端绑定的 RP 配置解析器。
     *
     * @param query 数据库驱动的租户 RP 配置查询
     * @return RP 配置解析器
     */
    @Bean
    @ConditionalOnMissingBean(WebAuthnRelyingPartyPort.class)
    public WebAuthnRelyingPartyPort apolloWebAuthnRpConfigurationResolver(
            TenantPasskeyRpConfigurationQuery query) {
        return (tenantId, clientId) -> query.resolve(tenantId.value(), clientId)
                .map(configuration -> new WebAuthnRpConfiguration(tenantId.value(), clientId,
                        configuration.getRpId(), configuration.getOrigins()));
    }

    /**
     * 创建基于部署配置的 Passkey 注册策略。
     *
     * @param properties WebAuthn RP 配置
     * @return 注册策略
     */
    @Bean
    @ConditionalOnMissingBean(PasskeyRegistrationPolicy.class)
    public PasskeyRegistrationPolicy apolloPasskeyRegistrationPolicy(ApolloWebAuthnRpProperties properties) {
        return properties::getMaxCredentials;
    }

    /**
     * 创建宿主策略解析器，供标准策略化 WebAuthn ceremony 消费。
     *
     * @param relyingPartyPort   租户 / 客户端 RP 配置端口
     * @param registrationPolicy Passkey 注册上限策略
     * @param properties         WebAuthn 部署参数
     * @return Apollo 宿主策略解析器
     */
    @Bean
    @ConditionalOnMissingBean(WebAuthnPolicyResolver.class)
    public WebAuthnPolicyResolver apolloWebAuthnPolicyResolver(
            WebAuthnRelyingPartyPort relyingPartyPort,
            PasskeyRegistrationPolicy registrationPolicy,
            ApolloWebAuthnRpProperties properties) {
        return new ApolloWebAuthnPolicyResolver(relyingPartyPort, registrationPolicy, properties);
    }
}
