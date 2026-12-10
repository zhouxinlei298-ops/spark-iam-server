package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 签名密钥运行期收敛配置，前缀 {@code spark.iam.authorization-server.signing-key.refresh}。
 * </p>
 *
 * <p>0006 第 5 节：{@code enabled} 默认 false（灰度后再开）；interval 与 initial-delay 与
 * {@code SigningKeyRefreshScheduler} 的 {@code @Scheduled} 占位符同名，
 * 保证配置可发现、可文档化。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-12-10
 */
@Setter
@Getter
@ConfigurationProperties(prefix = "spark.iam.authorization-server.signing-key.refresh")
@Component
public class SigningKeyRefreshProperties {
    /** 是否装配运行期收敛器（默认关闭，灰度后再开）。 */
    private boolean enabled;
    /** 收敛轮询间隔（毫秒），默认 60000。 */
    private long intervalMillis = 60000L;
    /** 首次收敛延迟（毫秒），默认 30000。 */
    private long initialDelayMillis = 30000L;
}