package com.github.sparkzxl.oauth.bff.infrastructure.sensitiveoperation;

import java.net.URI;
import java.time.Duration;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * <p>
 * BFF 敏感操作上下文作废入口配置。
 * </p>
 *
 * <p>默认关闭。启用后只配置部署本地作废端点；服务凭据不再单独配置，直接读取授权服务器侧
 * {@code spark-iam.sensitive-operation.context-invalidation.service-token}（同一 Spring
 * 环境，两端天然同值，且 BFF 不独立部署）。凭据不允许进入日志、响应或事件正文。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "spark-iam.bff.sensitive-operation-invalidation")
public class BffSensitiveOperationInvalidationProperties {

    /**
     * 是否启用 BFF 敏感操作上下文作废。
     */
    private boolean enabled;
    /**
     * 部署本地作废端点地址。
     */
    private URI invalidationUri;
    /**
     * 连接超时。
     */
    private Duration connectTimeout = Duration.ofSeconds(2);
    /**
     * 读取超时。
     */
    private Duration readTimeout = Duration.ofSeconds(5);
}
