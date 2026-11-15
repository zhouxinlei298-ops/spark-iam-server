package com.github.sparkzxl.oauth.iam.telemetry.application.model;

import com.github.sparkzxl.iam.core.audit.IamAuditEventType;

/**
 * <p>
 * Apollo BFF 租户切换安全审计事件类型合同。
 * </p>
 *
 * <p>这些事件属于 Apollo User Center 的产品边界，不属于 SparkIAM 内置 IAM 事件；
 * ingress 必须继续按事件、结果、原因码和客户端的组合执行严格校验。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-16
 */
public final class BffTenantSwitchSecurityAuditEventType {

    /**
     * BFF 租户切换允许决策已被安全审计 ingress 受理。
     */
    public static final IamAuditEventType ACCEPTED =
            IamAuditEventType.of("BFF_TENANT_SWITCH_ACCEPTED");

    /**
     * BFF 租户切换被安全规则拒绝。
     */
    public static final IamAuditEventType DENIED =
            IamAuditEventType.of("BFF_TENANT_SWITCH_DENIED");

    private BffTenantSwitchSecurityAuditEventType() {
    }
}
