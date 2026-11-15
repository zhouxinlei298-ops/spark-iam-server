package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.config;

import com.alibaba.cloud.nacos.NacosConfigManager;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssManagementEnvironment;
import com.github.sparkzxl.oauth.administration.platform.application.service.DictService;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantInfoRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.management.OssManagementEnvironmentAdapter;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.secret.OssSealedCredentialStore;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * 管理面独立装配，允许在首次Nacos文档创建前提交数据库配置与发布任务。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ApolloOssProperties.class)
public class OssManagementConfiguration {

    /**
     * 装配管理环境与凭据保护适配器。
     *
     * @param properties           Apollo部署侧OSS完整配置
     * @param manager              Nacos配置管理器，提供当前受控环境的连接信息
     * @param deployment           读取当前部署环境允许的目标与服务配置
     * @param tenantInfoRepository 租户目录仓储，提供可选择的启用租户
     * @param dictService          字典服务，提供受控消费服务目录
     * @param credentialStore      OSS凭据数据库密文存储
     * @return 管理目标及保护凭据的环境适配器
     */
    @Bean
    public OssManagementEnvironment ossManagementEnvironment(
            ApolloOssProperties properties,
            NacosConfigManager manager,
            Environment deployment,
            TenantInfoRepository tenantInfoRepository,
            DictService dictService,
            OssSealedCredentialStore credentialStore) {
        return new OssManagementEnvironmentAdapter(
                properties, manager, deployment, tenantInfoRepository, dictService, credentialStore);
    }
}
