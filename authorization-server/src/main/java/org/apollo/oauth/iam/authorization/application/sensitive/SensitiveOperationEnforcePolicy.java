package org.apollo.oauth.iam.authorization.application.sensitive;

/**
 * 步进执行灰度开关端口（051 方案 §8）。
 *
 * <p>application 层通过本端口读取 enforce 取值；部署配置绑定（{@code spark-iam.sensitive-operation.enforce}）
 * 属于 infrastructure 细节，由适配器实现，保证 Nacos 热更新即时生效。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
public interface SensitiveOperationEnforcePolicy {

    /**
     * 是否强制校验执行证据。
     *
     * @return true = enforce；false = audit-only（缺证据记告警审计并放行）
     */
    boolean enforce();
}
