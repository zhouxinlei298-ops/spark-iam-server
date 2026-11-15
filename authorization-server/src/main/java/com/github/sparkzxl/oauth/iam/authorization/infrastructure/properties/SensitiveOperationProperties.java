package com.github.sparkzxl.oauth.iam.authorization.infrastructure.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 敏感操作步进验证配置（051 方案）。
 *
 * <p>执行守卫为 enforce-only（②-a 已固化）：缺证据一律拒绝，不保留运行期免验证能力（051 D7）。</p>
 *
 * <p>{@link #enabled}=false 是显式运维豁免（0013 方案 §4）：挑战链与执行端全链路关闭，
 * 敏感操作无需二次验证直接执行；EXECUTED 审计带 bypass 标记（0013 D7）事后可辨识。
 * 默认 true（fail-closed）。Nacos 变更经 ConfigurationPropertiesRebinder 热重绑生效，
 * 引用方在调用期读取、无需重启。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
@Data
@Component
@ConfigurationProperties(prefix = "spark-iam.sensitive-operation")
public class SensitiveOperationProperties {

    /**
     * 总开关：false = 全链路关闭（挑战链+执行端全部豁免）；默认 true（fail-closed）。
     */
    private boolean enabled = true;

    /**
     * 上下文作废内部端点配置（B7：工作租户切换 / 登出作废该主体全部活跃挑战与未消费证据）。
     */
    private final ContextInvalidation contextInvalidation = new ContextInvalidation();

    /**
     * 上下文作废内部端点配置。
     */
    @Data
    public static class ContextInvalidation {

        /**
         * 是否装配内部作废端点；关闭时 B7 依赖挑战键租户绑定与证据 TTL 兜底。
         */
        private boolean enabled = true;

        /**
         * BFF 服务凭据（Bearer，UTF-8 ≥32 字节；与 BFF 侧同值）。
         */
        private String serviceToken;
    }
}
