package com.github.sparkzxl.oauth.iam.authorization.infrastructure.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/**
 * <p>
 * 认证领域共享时间源装配。
 * </p>
 * <p>
 * 认证与附加验证的持久化时间必须来自应用侧时钟，避免依赖数据库方言函数；容器内可能存在其他专用
 * 时间源，因此这里声明为 primary，保证认证组件的按类型注入稳定。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
@Configuration
public class AuthenticationClockConfiguration {

    /**
     * 提供认证与附加验证共享的时间源。
     *
     * @return 系统默认时区时间源
     */
    @Primary
    @Bean("iamAuthenticationClock")
    public Clock iamAuthenticationClock() {
        return Clock.systemDefaultZone();
    }
}
