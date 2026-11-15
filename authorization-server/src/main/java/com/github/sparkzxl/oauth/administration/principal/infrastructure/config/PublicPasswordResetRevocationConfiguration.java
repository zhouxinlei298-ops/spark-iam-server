package com.github.sparkzxl.oauth.administration.principal.infrastructure.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 撤销待办 UTC 时钟装配，不在业务方法中读取部署配置。
 *
 * @author zhouxinlei
 * @since 2026-10-19
 */
@Configuration(proxyBeanMethods = false)
public class PublicPasswordResetRevocationConfiguration {
    /**
     * 提供独立命名时钟，测试可传入可控时钟，无测试专用构造器。
     *
     * @return 撤销执行及租约比较使用的系统 UTC 时钟
     */
    @Bean
    public Clock publicPasswordResetRevocationClock() {
        return Clock.systemUTC();
    }
}
