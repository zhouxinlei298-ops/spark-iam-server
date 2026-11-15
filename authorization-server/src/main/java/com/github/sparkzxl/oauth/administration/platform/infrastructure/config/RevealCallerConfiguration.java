package com.github.sparkzxl.oauth.administration.platform.infrastructure.config;

import com.github.sparkzxl.oauth.administration.platform.application.port.RevealCallerRegistry;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.security.ConfiguredRevealCallerRegistry;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * <p>
 * 揭示调用方准入装配
 * </p>
 * <p>
 * 把配置驱动的登记表暴露为应用层端口实现；宿主可用同名 Bean 覆盖默认登记策略。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-15
 */
@Configuration
@EnableConfigurationProperties(RevealCallerProperties.class)
public class RevealCallerConfiguration {

    /**
     * 装配揭示调用方登记表。
     *
     * @param properties 登记配置
     * @return 揭示调用方登记表
     */
    @Bean
    @ConditionalOnMissingBean(RevealCallerRegistry.class)
    public RevealCallerRegistry revealCallerRegistry(RevealCallerProperties properties) {
        return new ConfiguredRevealCallerRegistry(properties.registeredCallerSet());
    }
}
