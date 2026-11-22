package com.github.sparkzxl.oauth.bootstrap.config;

import com.baomidou.mybatisplus.autoconfigure.ConfigurationCustomizer;
import com.github.sparkzxl.log.event.HttpRequestLogListener;
import com.github.sparkzxl.log.event.OptLogListener;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.application.service.OperateLogService;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.config.DataSmsProperties;
import com.github.sparkzxl.oauth.bootstrap.framework.handler.LocalDateTimeTypeHandler;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.properties.SmsPlatformProperties;
import java.util.regex.Pattern;
import org.apache.commons.lang3.StringUtils;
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
@EnableConfigurationProperties({SmsPlatformProperties.class, DataSmsProperties.class})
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
    /** 口令类字段名，命中即在请求日志中打码，防止凭据明文进入应用日志。捕获组 1=字段名。 */
    private static final Pattern SENSITIVE_PARAM_PATTERN = Pattern.compile(
            "\"((?:password|pwd|secret|token|credential|clientSecret|accessToken|refreshToken))\"\\s*:\\s*\"(.*?)\"",
            Pattern.CASE_INSENSITIVE);

    @Bean
    public HttpRequestLogListener httpRequestLogListener() {
        return new HttpRequestLogListener(requestInfoLog ->
                log.info("请求接口名【{}】,请求IP【{}】,请求接口：【{}】请求耗时：【{}】,请求入参【{}】",
                        requestInfoLog.getCategory(),
                        requestInfoLog.getIp(),
                        requestInfoLog.getRequestUrl(),
                        requestInfoLog.getConsumingTime(),
                        maskSensitiveParams(requestInfoLog.getRequestParams())));
    }

    /**
     * 对请求入参中的口令类字段做统一打码。
     *
     * @param params 原始入参文本参数
     * @return 脱敏后的入参文本
     * @author zhouxinlei
     * @since 2026-11-22
     */
    static String maskSensitiveParams(String params) {
        if (StringUtils.isBlank(params)) {
            return params;
        }
        // 捕获组 1=字段名：键保留、值整体替换为 ******。
        // 不可用「$1******"」这类把值留在原地的替换（002 评审发现：值会原样进日志且破坏 JSON 结构）。
        // 值内含转义引号（\"）时非贪婪匹配止于首个引号，属日志脱敏尽力而为的可接受边界。
        return SENSITIVE_PARAM_PATTERN.matcher(params).replaceAll("\"$1\":\"******\"");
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

}
