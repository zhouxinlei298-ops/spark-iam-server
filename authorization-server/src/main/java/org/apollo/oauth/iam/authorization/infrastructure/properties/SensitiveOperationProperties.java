package org.apollo.oauth.iam.authorization.infrastructure.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 敏感操作步进验证配置（051 方案 §8 灰度开关）。
 *
 * <p>{@code enforce} 缺省 {@code false} = audit-only：守卫缺证据时记录告警审计但不阻断，
 * 用于灰度期暴露前端接入遗漏；告警清零后切 {@code true} 并固化为 enforce-only（D7：
 * 不保留运行期免验证能力，本开关仅服务灰度窗口）。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
@Data
@Component
@ConfigurationProperties(prefix = "spark-iam.sensitive-operation")
public class SensitiveOperationProperties {

    /**
     * 是否强制校验执行证据；false = audit-only（缺证据记告警审计并放行）。
     */
    private boolean enforce = false;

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
