package com.github.sparkzxl.oauth.bootstrap.config;

import com.github.sparkzxl.iam.core.oauth2.LogoutConfirmationPolicy;
import com.github.sparkzxl.iam.spring.web.server.logout.LogoutConfirmationPolicyProvider;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.LogoutConfirmationPolicyQuery;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 客户端退出确认策略的宿主装配。
 *
 * <p>策略唯一权威来源是管理面 {@code sys_application_client_policy.logout_confirmation_policy}：
 * DB 有合法值即采用；列缺失、旧值别名或非法值分别按 {@link LogoutConfirmationPolicy#fromProperty}
 * 的失败关闭规则处理。产品裁决（2026-11-10）：普通三方 client 默认免确认，但免确认仍必须由
 * 合法且与当前 SSO 会话绑定的 {@code id_token_hint} 证明；master 等需要确认的客户端由 DB 显式
 * 配置 {@code CONFIRMATION_REQUIRED}。</p>
 *
 * <p>不再有服务凭据、白名单或内部签发端点：宿主不得绕开框架自建退出信任链。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-08
 */
@Configuration(proxyBeanMethods = false)
public class LogoutConfirmationPolicyConfiguration {

    private static final Logger log = LoggerFactory.getLogger(LogoutConfirmationPolicyConfiguration.class);

    /**
     * 创建客户端退出策略提供者。
     *
     * @param query 管理面策略查询
     * @return 策略提供者
     */
    @Bean
    @ConditionalOnMissingBean(LogoutConfirmationPolicyProvider.class)
    public LogoutConfirmationPolicyProvider logoutConfirmationPolicyProvider(
            LogoutConfirmationPolicyQuery query) {
        return (clientId, registeredPolicy) -> {
            if (clientId == null || clientId.trim().isEmpty()) {
                // 无法识别客户端时不得按免确认处理。
                return LogoutConfirmationPolicy.CONFIRMATION_REQUIRED;
            }
            try {
                LogoutConfirmationPolicy fromDb = query.find(clientId);
                if (fromDb != null) {
                    return fromDb;
                }
            } catch (RuntimeException unavailable) {
                // 策略不可读时失败关闭：退回确认页，绝不静默允许免确认。
                log.warn("logout confirmation policy unavailable; falling back to confirmation "
                        + "| clientId={} errorType={}", clientId,
                        unavailable.getClass().getSimpleName());
                return LogoutConfirmationPolicy.CONFIRMATION_REQUIRED;
            }
            return LogoutConfirmationPolicy.CONFIRMATION_NOT_REQUIRED;
        };
    }
}
