package com.github.sparkzxl.oauth.bff.infrastructure.audit;

import com.github.sparkzxl.iam.core.observability.CorrelationContext;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.bff.domain.policy.BffTenantSwitchDenialReason;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSession;

/**
 * <p>
 * 创建 BFF 租户切换审计信封与不可逆幂等键。
 * </p>
 *
 * <p>会话标识只参与 HMAC 输入，绝不进入可发送正文或日志。相同事件类型、结果、
 * 拒绝原因、会话和来源/目标租户组合会生成稳定幂等键。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-16
 */
public final class BffTenantSwitchSecurityAuditEventFactory {

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private final byte[] idempotencyKeySecret;

    /**
     * 创建审计信封工厂。
     *
     * @param idempotencyKeySecret 仅由 BFF 持有的幂等键派生密钥
     * @throws IllegalArgumentException 密钥为空或 UTF-8 字节长度小于 32 时抛出
     */
    public BffTenantSwitchSecurityAuditEventFactory(String idempotencyKeySecret) {
        if (StringUtils.isBlank(idempotencyKeySecret)) {
            throw new IllegalArgumentException("BFF security audit idempotency key secret is required");
        }
        byte[] secret = idempotencyKeySecret.getBytes(StandardCharsets.UTF_8);
        if (secret.length < 32) {
            throw new IllegalArgumentException(
                    "BFF security audit idempotency key secret must contain at least 32 bytes");
        }
        this.idempotencyKeySecret = secret;
    }

    /**
     * 为授权通过的租户切换构造最小安全审计信封。
     *
     * @param session        已认证的 BFF 服务端会话
     * @param targetTenantId 已规范化的目标租户引用
     * @return 可提交至可靠审计入口的事件
     */
    public BffTenantSwitchSecurityAuditEvent create(BffSession session, String targetTenantId) {
        return createEvent(session, targetTenantId, BffTenantSwitchAuditOutcome.ACCEPTED, null);
    }

    /**
     * 为被安全规则拒绝的租户切换构造最小安全审计信封。
     *
     * @param session        已认证的 BFF 服务端会话
     * @param targetTenantId 已规范化的目标租户引用
     * @param reason         服务端判定的稳定拒绝原因
     * @return 可提交至可靠审计入口的事件
     * @throws IllegalArgumentException reason 为空时抛出
     */
    public BffTenantSwitchSecurityAuditEvent createDenied(BffSession session, String targetTenantId,
                                                          BffTenantSwitchDenialReason reason) {
        if (reason == null) {
            throw new IllegalArgumentException("BFF tenant switch denial reason is unsupported");
        }
        return createEvent(session, targetTenantId, BffTenantSwitchAuditOutcome.DENIED, reason.code());
    }

    private BffTenantSwitchSecurityAuditEvent createEvent(BffSession session, String targetTenantId,
                                                          BffTenantSwitchAuditOutcome outcome,
                                                          String reasonCode) {
        if (session == null || session.identity() == null || session.identity().principal() == null) {
            throw new IllegalArgumentException("BFF session identity is required for security audit");
        }
        String sourceTenantId = StringUtils.defaultString(session.selectedTenantId());
        return new BffTenantSwitchSecurityAuditEvent(outcome, session.registrationId(),
                reference("actor", session.identity().principal().subject()),
                reference("tenant", sourceTenantId), reference("tenant", targetTenantId), reasonCode,
                CorrelationContext.current(), idempotencyKey(session.sessionId(), sourceTenantId, targetTenantId,
                outcome.eventType(), outcome.result(), reasonCode));
    }

    private String idempotencyKey(String sessionId, String sourceTenantId, String targetTenantId,
                                  String eventType, String result, String reasonCode) {
        if (StringUtils.isBlank(sessionId)) {
            throw new IllegalArgumentException("BFF session id is required for security audit idempotency");
        }
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(idempotencyKeySecret, HMAC_ALGORITHM));
            return digest(mac, "idempotency\n" + eventType + '\n' + result + '\n' + sessionId + '\n'
                    + sourceTenantId + '\n' + targetTenantId + '\n' + StringUtils.defaultString(reasonCode));
        } catch (Exception exception) {
            throw new IllegalStateException("BFF security audit idempotency key creation failed", exception);
        }
    }

    private String reference(String namespace, String value) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(idempotencyKeySecret, HMAC_ALGORITHM));
            return digest(mac, namespace + '\n' + StringUtils.defaultString(value));
        } catch (Exception exception) {
            throw new IllegalStateException("BFF security audit reference creation failed", exception);
        }
    }

    private static String digest(Mac mac, String material) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(
                mac.doFinal(material.getBytes(StandardCharsets.UTF_8)));
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim();
        return normalized.isEmpty() ? null : normalized;
    }
}
