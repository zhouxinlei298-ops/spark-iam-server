package com.github.sparkzxl.oauth.bootstrap.config;

import com.alibaba.cloud.nacos.NacosConfigManager;
import com.alibaba.nacos.api.config.ConfigService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * ProtectionNacos配置服务配置。
 *
 * @author zhouxinlei
 * @since 2026-09-27
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnClass(NacosConfigManager.class)
public class ProtectionNacosConfigServiceConfiguration {

    /**
     * protectionNacos配置服务。
     *
     * @param nacosConfigManager nacos配置Manager参数
     * @return 处理结果
     */
    @Bean
    @ConditionalOnMissingBean(name = "protectionNacosConfigService")
    @org.springframework.context.annotation.Primary
    public ConfigService protectionNacosConfigService(NacosConfigManager nacosConfigManager) {
        return nacosConfigManager.getConfigService();
    }
}
