package com.github.sparkzxl.oauth.administration.platform.infrastructure.config;

import com.github.sparkzxl.oauth.administration.platform.infrastructure.job.DataProtectionBulkTaskPoller;
import com.github.sparkzxl.oauth.administration.shared.application.port.RequestContextScope;
import com.github.sparkzxl.oauth.protection.application.service.ProtectionBulkTaskExecutionService;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 数据保护批量任务调度装配。
 *
 * <p>调度入口固定为 authorization-server 内的 Spring {@code @Scheduled} 轮询，只依赖 adapter 的任务执行端口和
 * 任务级数据库租约；不引入 Quartz、XXL-Job 或额外调度模块。</p>
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(DataProtectionBulkTaskProperties.class)
public class DataProtectionBulkTaskConfiguration {

    /**
     * 批量治理任务轮询器。
     *
     * @param executionService     adapter 任务执行端口
     * @param properties           调度配置
     * @param requestContextScope  租户上下文写入端口
     * @return 批量治理任务轮询器
     */
    @Bean
    public DataProtectionBulkTaskPoller dataProtectionBulkTaskPoller(
            ProtectionBulkTaskExecutionService executionService,
            DataProtectionBulkTaskProperties properties,
            RequestContextScope requestContextScope) {
        return new DataProtectionBulkTaskPoller(executionService, properties, requestContextScope);
    }
}
