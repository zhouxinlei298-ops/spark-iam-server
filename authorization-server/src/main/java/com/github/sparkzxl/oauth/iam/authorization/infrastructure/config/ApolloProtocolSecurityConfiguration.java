package com.github.sparkzxl.oauth.iam.authorization.infrastructure.config;

import com.github.sparkzxl.iam.spring.web.server.configuration.AuthorizationServerSecurityEndpoints;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

/**
 * <p>
 * 协议安全链：让 IAM 协议过滤器先处理白名单端点，避免宿主全局安全链抢先拒绝。
 * </p>
 *
 * <p>命名统一为 {@code Apollo*}（原 {@code SparkIamProtocolSecurityConfiguration}）：本包内全部是 Apollo 侧
 * 的协议装配类。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 15:30:00
 */
@Configuration
@EnableWebSecurity
@ConditionalOnClass(SecurityFilterChain.class)
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloProtocolSecurityConfiguration {

    /**
     * sparkIam协议安全过滤器Chain。
     *
     * @param http      HTTP参数
     * @param endpoints 端点参数
     * @return 处理结果
     */
    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE)
    public SecurityFilterChain sparkIamProtocolSecurityFilterChain(
            HttpSecurity http, AuthorizationServerSecurityEndpoints endpoints) throws Exception {
        http.requestMatcher(protocolRequestMatcher(endpoints))
                .csrf().disable()
                .requestCache().disable()
                .securityContext().disable()
                .sessionManagement().sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                .and()
                .authorizeRequests().anyRequest().permitAll()
                .and()
                .httpBasic().disable()
                .formLogin().disable()
                .logout().disable();
        return http.build();
    }

    static RequestMatcher protocolRequestMatcher(AuthorizationServerSecurityEndpoints endpoints) {
        List<RequestMatcher> matchers = new ArrayList<>();
        for (String path : endpoints.permitAllPaths()) {
            matchers.add(new AntPathRequestMatcher(path));
        }
        return new OrRequestMatcher(matchers);
    }
}
