package com.github.sparkzxl.oauth.iam.authorization.infrastructure.config;

import com.github.sparkzxl.iam.server.client.ClientSecretVerifier;
import com.github.sparkzxl.iam.server.client.RegisteredClientRepository;
import com.github.sparkzxl.iam.server.client.auth.ClientAuthenticationProvider;
import com.github.sparkzxl.iam.server.client.auth.ClientSecretBasicAuthenticationProvider;
import com.github.sparkzxl.iam.server.client.auth.ClientSecretPostAuthenticationProvider;
import com.github.sparkzxl.iam.server.client.auth.DelegatingClientAuthenticationProvider;
import com.github.sparkzxl.iam.server.client.auth.PublicClientAuthenticationProvider;
import com.github.sparkzxl.iam.server.policy.DefaultProtocolPolicyChain;
import com.github.sparkzxl.iam.server.policy.ProtocolPolicy;
import com.github.sparkzxl.iam.server.policy.ProtocolPolicyChain;
import java.util.Arrays;
import java.util.stream.Collectors;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ClientAuthenticationSecurityGuard;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.ApolloProtocolPolicyProperties;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.PolicyEnforcingClientAuthenticationProvider;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * <p>
 * 协议核心装配：客户端认证链 + 协议策略链/属性。
 * </p>
 *
 * <p>这两件事共同定义"谁能进入协议端点、进入后按哪套策略判定"，且都被授权服务器运行时直接消费，
 * 因此合并为一个配置类；签名密钥、扩展 grant、SSO 隔离、审计与 Spring Security 链各自独立成类
 * （见同包 {@code package-info.java} 的分类表）。</p>
 *
 * <p>客户端认证链只做装配，不做策略判定：每个 provider 外层包一层
 * {@link PolicyEnforcingClientAuthenticationProvider}，策略判定与认证失败计数仍由该装饰器负责。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 15:30:00
 */
@Configuration
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
@EnableConfigurationProperties({ApolloProtocolPolicyProperties.class, ApolloProtocolPlaneProperties.class})
public class ApolloProtocolCoreConfiguration {

    /**
     * 装配客户端认证链（basic / post / public），每个 provider 外层增加租户策略与失败计数装饰。
     *
     * @param clientRepository 注册客户端仓库
     * @param secretVerifier   客户端密钥校验器
     * @param guard            客户端认证安全 guard
     * @return 客户端认证代理器
     */
    @Bean
    public DelegatingClientAuthenticationProvider delegatingClientAuthenticationProvider(
            RegisteredClientRepository clientRepository, ClientSecretVerifier secretVerifier,
            ClientAuthenticationSecurityGuard guard) {
        ClientAuthenticationProvider basic = new PolicyEnforcingClientAuthenticationProvider(clientRepository,
                new ClientSecretBasicAuthenticationProvider(clientRepository, secretVerifier), guard);
        ClientAuthenticationProvider post = new PolicyEnforcingClientAuthenticationProvider(clientRepository,
                new ClientSecretPostAuthenticationProvider(clientRepository, secretVerifier), guard);
        ClientAuthenticationProvider publicClient = new PolicyEnforcingClientAuthenticationProvider(clientRepository,
                new PublicClientAuthenticationProvider(clientRepository), guard);
        return new DelegatingClientAuthenticationProvider(Arrays.asList(basic, post, publicClient));
    }

    /**
     * 组装协议策略链；未注册任何策略时链为空（判定退化为放行，与既有语义一致）。
     *
     * @param policies 宿主的协议策略
     * @return 协议策略链
     */
    @Bean
    public ProtocolPolicyChain apolloProtocolPolicyChain(ObjectProvider<ProtocolPolicy> policies) {
        return new DefaultProtocolPolicyChain(policies.orderedStream().collect(Collectors.toList()));
    }
}
