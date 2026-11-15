package com.github.sparkzxl.oauth.iam.authorization.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 交互完成回执配置。
 *
 * <p>通用协议侧能力，默认关闭；开启后宿主在交互以已认证身份完成时记录短 TTL 回执，
 * 并暴露部署内部查询端点，供可信网关在响应出站前执行统一策略。服务凭据至少 32 字节，
 * 缺失或过短时装配失败。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-30
 */
@ConfigurationProperties(prefix = "spark-iam.interaction-completion")
public class InteractionCompletionProperties {

    /** 完成回执启用状态。 */
    private boolean enabled;

    /** 网关到回执查询端点的服务凭据；UTF-8 编码后至少 32 字节。 */
    private String serviceToken;

    /** 回执存活秒数；默认 5 分钟。 */
    private long ttlSeconds = 300L;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getServiceToken() {
        return serviceToken;
    }

    public void setServiceToken(String serviceToken) {
        this.serviceToken = serviceToken;
    }

    public long getTtlSeconds() {
        return ttlSeconds;
    }

    public void setTtlSeconds(long ttlSeconds) {
        this.ttlSeconds = ttlSeconds;
    }
}
