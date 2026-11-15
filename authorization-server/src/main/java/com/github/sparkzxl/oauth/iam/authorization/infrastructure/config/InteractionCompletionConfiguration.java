package com.github.sparkzxl.oauth.iam.authorization.infrastructure.config;

import com.github.sparkzxl.iam.spring.boot.autoconfigure.IamFeatureEnabled;
import com.github.sparkzxl.oauth.iam.authorization.application.service.InteractionCompletionQueryService;
import com.github.sparkzxl.oauth.iam.authorization.application.service.InteractionCompletionStore;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 交互完成回执装配。
 *
 * <p>通用协议侧能力，默认关闭；开启后装配回执存储、查询服务与内部查询端点所需依赖。
 * 服务凭据缺失或不足 32 字节时查询服务构造即失败，阻止以弱凭据运行。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-30
 */
@Configuration
@IamFeatureEnabled("interaction-completion")
@EnableConfigurationProperties(InteractionCompletionProperties.class)
public class InteractionCompletionConfiguration {

    /**
     * 装配回执查询服务。
     *
     * @param store      完成回执存储
     * @param properties 回执配置
     * @return 查询服务
     */
    @Bean
    public InteractionCompletionQueryService interactionCompletionQueryService(
            InteractionCompletionStore store, InteractionCompletionProperties properties) {
        return new InteractionCompletionQueryService(store, properties.getServiceToken());
    }
}
