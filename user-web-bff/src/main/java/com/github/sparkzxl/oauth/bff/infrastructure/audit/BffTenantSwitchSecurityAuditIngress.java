package com.github.sparkzxl.oauth.bff.infrastructure.audit;

import com.github.sparkzxl.oauth.bff.domain.policy.BffTenantSwitchDenialReason;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSession;

/**
 * <p>
 * BFF 租户切换可靠安全审计入口。
 * </p>
 *
 * <p>实现必须在返回前确认下游审计入口已受理事件；调用方据此决定是否提交
 * 本地租户选择变更，或在可靠记录拒绝后返回授权拒绝。该端口不依赖授权服务器
 * 的持久化实现。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-16
 */
public interface BffTenantSwitchSecurityAuditIngress {

    /**
     * 关闭安全审计时保持 BFF 原有行为的空实现。
     */
    BffTenantSwitchSecurityAuditIngress NO_OP = new BffTenantSwitchSecurityAuditIngress() {
        @Override
        public void publish(BffSession session, String targetTenantId) {
            // 安全审计关闭时保持原有行为，不产生可靠审计事件。
        }

        @Override
        public void publishDenied(BffSession session, String targetTenantId, BffTenantSwitchDenialReason reason) {
            // 安全审计关闭时保持原有 403 拒绝行为。
        }
    };

    /**
     * 提交一条租户切换审计事件。
     *
     * @param session        已认证的 BFF 服务端会话
     * @param targetTenantId 已规范化的目标租户引用
     */
    void publish(BffSession session, String targetTenantId);

    /**
     * 提交一条租户切换拒绝审计事件。
     *
     * @param session        已认证的 BFF 服务端会话
     * @param targetTenantId 已规范化的目标租户引用
     * @param reason         服务端判定的稳定拒绝原因
     */
    default void publishDenied(BffSession session, String targetTenantId, BffTenantSwitchDenialReason reason) {
        throw new UnsupportedOperationException("BFF tenant switch denial audit is not implemented");
    }
}
