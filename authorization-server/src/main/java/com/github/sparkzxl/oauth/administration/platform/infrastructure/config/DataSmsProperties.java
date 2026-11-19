package com.github.sparkzxl.oauth.administration.platform.infrastructure.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 数据网关短信客户端配置。
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "spark.iam.data-sms")
public class DataSmsProperties {

    private String tenantId;

}
