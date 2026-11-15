package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.config;

import com.alibaba.cloud.nacos.NacosConfigManager;
import com.alibaba.nacos.api.NacosFactory;
import com.alibaba.nacos.api.PropertyKeyConst;
import com.alibaba.nacos.api.config.ConfigService;
import com.github.sparkzxl.oss.executor.OssExecutorFactoryContext;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.runtime.ApolloOssNacosSubscriber;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.runtime.OssPublishedRuntime;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.secret.OssSealedCredentialStore;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.Instant;
import java.util.Properties;

/**
 * Apollo侧装配独立Nacos客户端及本地凭据解析，未启用时不改变存量运行方式。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-06 20:12:39
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ApolloOssProperties.class)
@Conditional(ApolloOssProperties.RuntimeEnabled.class)
public class ApolloOssRuntimeConfiguration {

    /**
     * 创建用于订阅指定OSS目标的配置服务。
     *
     * @param manager       Nacos配置管理器，提供当前受控环境的连接信息
     * @param ossProperties OSSProperties参数
     * @return 指定目标的配置订阅服务
     */
    @Bean(name = "apolloOssConfigService", destroyMethod = "shutDown")
    public ConfigService apolloOssConfigService(
            NacosConfigManager manager, ApolloOssProperties ossProperties) throws Exception {
        ApolloOssProperties.Runtime settings = ossProperties.getRuntime();
        Properties nacosProperties = new Properties();
        nacosProperties.putAll(manager.getNacosConfigProperties().assembleConfigServiceProperties());
        if (settings.getServerAddress() != null) {
            nacosProperties.setProperty(PropertyKeyConst.SERVER_ADDR, settings.getServerAddress());
        }
        if (settings.getNamespace() != null) {
            nacosProperties.setProperty(PropertyKeyConst.NAMESPACE, settings.getNamespace());
        }
        return NacosFactory.createConfigService(nacosProperties);
    }

    /**
     * 装配具有固定服务身份的OSS发布快照运行时。
     *
     * @param factory       创建固定代际OSS操作句柄的工厂
     * @param ossProperties      当前服务固定目标的OSS运行时属性
     * @param store         OSS凭据数据库密文存储
     * @param applicationName Spring应用身份，同时作为OSS消费服务身份
     * @return 固定服务身份的OSS发布运行时
     */
    @Bean
    public OssPublishedRuntime apolloOssPublishedRuntime(
            OssExecutorFactoryContext factory,
            ApolloOssProperties ossProperties,
            OssSealedCredentialStore store,
            @Value("${spring.application.name:}") String applicationName) {
        String serviceCode = applicationName == null ? "" : applicationName.trim();
        if (serviceCode.isEmpty()) {
            throw new IllegalArgumentException("OSS运行服务身份未配置");
        }
        return new OssPublishedRuntime(
                factory,
                store,
                serviceCode,
                ossProperties.getRuntime().getEnvironment(),
                Clock.systemUTC());
    }

    /**
     * 报告生效版本、摘要和有效期，不暴露存储位置与凭据。OSS是托管文件管理能力，
     * 首份快照未发布时不应把认证核心服务判定为不可用；文件操作域仍保持失败关闭。
     *
     * @param runtime 固定服务身份的OSS运行时
     * @return 快照有效时UP，等待首份发布或快照过期时UNKNOWN
     */
    @Bean
    public HealthIndicator apolloOssRuntimeHealth(OssPublishedRuntime runtime) {
        return () -> {
            Instant expiry = runtime.getValidUntil();
            boolean valid = expiry != null && expiry.isAfter(Instant.now());
            Health.Builder health = valid ? Health.up() : Health.unknown();
            health.withDetail("effectiveVersion", runtime.getEffectiveVersion());
            if (runtime.getEffectiveDigest() != null) {
                health.withDetail("sha256", runtime.getEffectiveDigest());
            }
            if (expiry != null) {
                health.withDetail("validUntil", expiry.toString());
            }
            return health.build();
        };
    }

    /**
     * 装配指定DataId的OSS快照订阅器。
     *
     * @param client        指定目标的Nacos客户端
     * @param manager       Nacos配置管理器
     * @param ossProperties      OSSProperties参数
     * @param runtime       固定服务身份的OSS运行时
     * @return 指定DataId的发布快照订阅器
     */
    @Bean
    public ApolloOssNacosSubscriber apolloOssNacosSubscriber(
            @Qualifier("apolloOssConfigService") ConfigService client,
            NacosConfigManager manager,
            ApolloOssProperties ossProperties,
            OssPublishedRuntime runtime) {
        ApolloOssProperties.Runtime settings = ossProperties.getRuntime();
        String group =
                settings.getGroup() == null
                        ? manager.getNacosConfigProperties().getGroup()
                        : settings.getGroup();
        if (group == null || group.trim().isEmpty()) {
            throw new IllegalArgumentException("OSS运行配置分组不能为空");
        }
        return new ApolloOssNacosSubscriber(client, group, settings.getDataId(), runtime);
    }
}
