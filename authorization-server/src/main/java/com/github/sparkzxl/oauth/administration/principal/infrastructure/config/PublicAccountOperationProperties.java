package com.github.sparkzxl.oauth.administration.principal.infrastructure.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 公开账号数据库操作的有界事务策略；不提供绕过授权或延长流程的配置。
 *
 * @author zhouxinlei
 * @since 2026-10-19
 */
@Data
@Component
@ConfigurationProperties(prefix = "spark.iam.public-account.operation")
public class PublicAccountOperationProperties {
    /** 独立预留与业务事务均使用此超时；允许范围 1–60 秒。 */
    private int transactionTimeoutSeconds = 15;
}
