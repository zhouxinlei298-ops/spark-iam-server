package com.github.sparkzxl.oauth.iam.authorization.infrastructure;

import com.github.sparkzxl.iam.spring.web.failure.IamProtocolFailureRendererContract;
import com.github.sparkzxl.iam.spring.web.failure.IamWebResponseContract;
import com.github.sparkzxl.iam.spring.web.failure.IamWebResponseContractRouteProvider;
import com.github.sparkzxl.iam.spring.web.response.IamResponseWriter;
import com.github.sparkzxl.iam.spring.web.sso.SsoSessionCookieService;
import com.github.sparkzxl.iam.sso.SsoSessionService;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.bootstrap.support.advice.AuthorizationInteractionExceptionAdvice;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Collections;
import java.util.Map;

/**
 * <p>
 * Apollo 授权交互失败边界与 SSO 副作用的装配。
 * </p>
 *
 * <p>注册两个产物：
 * <ul>
 *   <li>{@link AuthorizationInteractionExceptionAdvice} —— 随 {@code spark-iam.enabled} 装配</li>
 *   <li>{@link SsoSessionEffect} —— 随交互 Controller 条件装配</li>
 * </ul>
 *
 * <p>2026-09-20：本类不再提供 {@link IamProtocolFailureRendererContract}。此前这里与
 * {@code ApolloProtocolFailureRenderingConfiguration} 各自声明了一个同为
 * {@code @ConditionalOnMissingBean} 的渲染器，先注册者静默胜出（实测胜出的是标准目录版本），
 * 交互目录因此只在对该目录直接构造的测试里生效，生产语义与测试语义长期分叉。
 * 现由 {@code ApolloProtocolFailureRenderingConfiguration} 作为唯一渲染器提供者，
 * 其目录为"框架标准目录 + Apollo 文案覆盖"。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-07 18:00:00
 */
@Configuration
@Slf4j
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class AuthorizationInteractionFailureConfiguration {

    /**
     * 将 Apollo 交互端点纳入 SparkIAM 的协议失败路由。
     *
     * @return 交互端点响应契约路由
     */
    @Bean
    public IamWebResponseContractRouteProvider apolloIamWebResponseContractRouteProvider() {
        Map<String, IamWebResponseContract> routes =
                Collections.singletonMap("/oauth/interactions", IamWebResponseContract.INTERACTION);
        return () -> routes;
    }

    /**
     * 装配交互端点第一批 Advice。
     *
     * @param failureRenderer 共享协议失败渲染器
     * @return 交互异常 Advice
     */
    @Bean
    public AuthorizationInteractionExceptionAdvice authorizationInteractionExceptionAdvice(
            IamProtocolFailureRendererContract failureRenderer) {
        return new AuthorizationInteractionExceptionAdvice(failureRenderer, new IamResponseWriter());
    }

    /**
     * 装配统一的 SSO 副作用执行器。
     *
     * @param ssoSessionServiceProvider       SSO 会话服务
     * @param ssoSessionCookieServiceProvider Cookie 写入服务
     * @return SSO 副作用执行器
     */
    @Bean
    public SsoSessionEffect ssoSessionEffect(
            ObjectProvider<SsoSessionService> ssoSessionServiceProvider,
            ObjectProvider<SsoSessionCookieService> ssoSessionCookieServiceProvider) {
        return new SsoSessionEffect(ssoSessionServiceProvider, ssoSessionCookieServiceProvider);
    }
}
