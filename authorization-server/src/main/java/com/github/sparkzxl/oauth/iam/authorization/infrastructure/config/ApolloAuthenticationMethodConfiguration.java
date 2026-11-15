package com.github.sparkzxl.oauth.iam.authorization.infrastructure.config;

import com.github.sparkzxl.iam.authentication.AuthenticationMethodRegistry;
import com.github.sparkzxl.iam.authentication.PasskeyAuthenticationMethodHandler;
import com.github.sparkzxl.iam.authentication.PasswordAuthenticationMethodHandler;
import com.github.sparkzxl.iam.authentication.SocialAuthenticationMethodHandler;
import com.github.sparkzxl.iam.core.observability.IamMetricsRecorder;
import com.github.sparkzxl.iam.core.observability.IamObservabilityEventListener;
import com.github.sparkzxl.iam.webauthn.WebAuthnCeremonyService;
import com.github.sparkzxl.iam.webauthn.WebAuthnCredentialLifecycleService;
import com.github.sparkzxl.iam.webauthn.WebAuthnCredentialLifecycleStore;
import com.github.sparkzxl.iam.webauthn.WebAuthnPolicyResolver;
import com.github.sparkzxl.iam.webauthn.YubicoRelyingPartyFactory;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * <p>
 * 装配 Apollo 认证 Handler 和 WebAuthn ceremony。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 11:20:00
 */
@Configuration
public class ApolloAuthenticationMethodConfiguration {

    /**
     * 创建协议隔离的 WebAuthn ceremony 服务。
     *
     * @param policyResolver  策略解析器参数
     * @param auditListener   审计监听器参数
     * @param metricsRecorder metricsRecorder参数
     * @return WebAuthn ceremony 服务
     */
    @Bean
    @ConditionalOnMissingBean
    public WebAuthnCeremonyService webAuthnCeremonyService(WebAuthnPolicyResolver policyResolver,
                                                           ObjectProvider<IamObservabilityEventListener> auditListener,
                                                           ObjectProvider<IamMetricsRecorder> metricsRecorder) {
        return new WebAuthnCeremonyService(new YubicoRelyingPartyFactory(), policyResolver,
                auditListener.getIfAvailable(() -> IamObservabilityEventListener.NO_OP),
                metricsRecorder.getIfAvailable(() -> IamMetricsRecorder.NO_OP));
    }

    /**
     * 创建 Apollo 凭据生命周期服务。
     *
     * @param lifecycleStore  宿主生命周期存储
     * @param auditListener   可选可观测性事件监听器
     * @param metricsRecorder 可选指标记录器
     * @return 凭据生命周期服务
     */
    @Bean
    @ConditionalOnMissingBean
    public WebAuthnCredentialLifecycleService webAuthnCredentialLifecycleService(
            WebAuthnCredentialLifecycleStore lifecycleStore,
            ObjectProvider<IamObservabilityEventListener> auditListener,
            ObjectProvider<IamMetricsRecorder> metricsRecorder) {
        return new WebAuthnCredentialLifecycleService(lifecycleStore,
                auditListener.getIfAvailable(() -> IamObservabilityEventListener.NO_OP),
                metricsRecorder.getIfAvailable(() -> IamMetricsRecorder.NO_OP));
    }

    /**
     * 创建 Apollo 可用的主体认证方法注册表。
     *
     * @param passwordHandler 密码认证处理器
     * @param passkeyHandler  Passkey 认证处理器
     * @param socialHandlers  社交处理器参数
     * @return 认证方法注册表
     */
    @Bean
    @ConditionalOnMissingBean
    public AuthenticationMethodRegistry authenticationMethodRegistry(
            PasswordAuthenticationMethodHandler passwordHandler,
            PasskeyAuthenticationMethodHandler passkeyHandler,
            ObjectProvider<SocialAuthenticationMethodHandler> socialHandlers) {
        java.util.List<com.github.sparkzxl.iam.authentication.AuthenticationMethodHandler> handlers =
                new java.util.ArrayList<>();
        handlers.add(passwordHandler);
        handlers.add(passkeyHandler);
        SocialAuthenticationMethodHandler socialHandler = socialHandlers.getIfAvailable();
        if (socialHandler != null) {
            handlers.add(socialHandler);
        }
        return new AuthenticationMethodRegistry(handlers);
    }
}
