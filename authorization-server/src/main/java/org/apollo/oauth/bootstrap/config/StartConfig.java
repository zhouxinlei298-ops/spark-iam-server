package org.apollo.oauth.bootstrap.config;

import com.baomidou.mybatisplus.autoconfigure.ConfigurationCustomizer;
import com.github.sparkzxl.log.event.HttpRequestLogListener;
import com.github.sparkzxl.log.event.OptLogListener;
import lombok.extern.slf4j.Slf4j;
import org.apollo.oauth.administration.platform.application.service.OperateLogService;
import org.apollo.oauth.bootstrap.framework.handler.LocalDateTimeTypeHandler;
import org.apollo.oauth.iam.authentication.infrastructure.properties.SmsPlatformProperties;
import org.apollo.open.docking.config.PlatformConfig;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 启动配置
 *
 * @author zhouxinlei
 * @since 2023-08-30 16:02:29
 */
@Slf4j
@EnableConfigurationProperties(SmsPlatformProperties.class)
@Configuration
public class StartConfig {

    /**
     * 配置Customizer。
     *
     * @return 处理结果
     */
    @Bean
    public ConfigurationCustomizer configurationCustomizer() {
        return configuration -> configuration.getTypeHandlerRegistry().register(new LocalDateTimeTypeHandler());
    }

    /**
     * HTTP请求日志监听器。
     *
     * @return 处理结果
     */
    @Bean
    public HttpRequestLogListener httpRequestLogListener() {
        return new HttpRequestLogListener(requestInfoLog ->
                log.info("请求接口名【{}】,请求IP【{}】,请求接口：【{}】请求耗时：【{}】,请求入参【{}】",
                        requestInfoLog.getCategory(),
                        requestInfoLog.getIp(),
                        requestInfoLog.getRequestUrl(),
                        requestInfoLog.getConsumingTime(),
                        requestInfoLog.getRequestParams()));
    }

    /**
     * opt日志监听器。
     *
     * @param operateLogService operate日志服务参数
     * @return 处理结果
     */
    @Bean
    public OptLogListener optLogListener(OperateLogService operateLogService) {
        return new OptLogListener(record -> {
            try {
                operateLogService.record(record);
            } catch (RuntimeException exception) {
                // 审计失败不得改变已经完成的业务响应。
                log.error("持久化操作审计失败: category={}, bizNo={}",
                        record.getCategory(), record.getBizNo(), exception);
            }
        });
    }

    /**
     * 平台配置。
     *
     * @return 处理结果
     */
    @Bean
    @ConfigurationProperties(prefix = "platform")
    public PlatformConfig platformConfig() {
        return new PlatformConfig();
    }

}
