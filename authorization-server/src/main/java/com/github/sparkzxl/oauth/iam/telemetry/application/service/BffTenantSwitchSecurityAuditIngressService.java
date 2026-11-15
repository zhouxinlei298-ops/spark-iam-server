package com.github.sparkzxl.oauth.iam.telemetry.application.service;

import com.github.sparkzxl.iam.core.audit.IamAuditAttribute;
import com.github.sparkzxl.iam.core.audit.IamAuditEvent;
import com.github.sparkzxl.iam.core.audit.IamAuditEventPublisher;
import com.github.sparkzxl.iam.core.audit.IamAuditEventResult;
import com.github.sparkzxl.iam.core.audit.IamAuditEventType;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Pattern;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.iam.telemetry.application.model.BffTenantSwitchSecurityAuditEventCommand;
import com.github.sparkzxl.oauth.iam.telemetry.application.model.BffTenantSwitchSecurityAuditEventType;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.config.SecurityAuditProperties;
import com.github.sparkzxl.oauth.sharedkernel.oauth.OauthConstant;

/**
 * <p>
 * 受理 BFF 租户切换安全审计 ingress。
 * </p>
 *
 * <p>该服务只接收 BFF 派生的 opaque 引用和 HMAC 幂等键。校验通过后在当前
 * HTTP 事务内写入 Security Audit Outbox；不读取 BFF Session、Cookie 或令牌。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-16
 */
public class BffTenantSwitchSecurityAuditIngressService {

    private static final IamAuditEventType EVENT_TYPE = BffTenantSwitchSecurityAuditEventType.ACCEPTED;
    private static final String RESULT = "SUCCESS";
    private static final IamAuditEventType DENIED_EVENT_TYPE = BffTenantSwitchSecurityAuditEventType.DENIED;
    private static final String DENIED_RESULT = "DENIED";
    private static final String REASON_NON_MANAGEMENT_REGISTRATION = "non_management_registration";
    private static final String REASON_ACTOR_OUTSIDE_MASTER_TENANT = "actor_outside_master_tenant";
    private static final String REASON_ACTOR_NOT_MASTER_USER_TYPE = "actor_not_master_user_type";
    private static final String AUTHORIZATION_PREFIX = "Bearer ";
    private static final Pattern OPAQUE_REFERENCE = Pattern.compile("[A-Za-z0-9_-]{43}");
    private static final Pattern CORRELATION_ID = Pattern.compile("[A-Za-z0-9._-]{1,128}");
    private static final Pattern CLIENT_ID = Pattern.compile("[A-Za-z0-9._-]{1,64}");
    private static final Set<String> DENIAL_REASONS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
            REASON_NON_MANAGEMENT_REGISTRATION, REASON_ACTOR_OUTSIDE_MASTER_TENANT,
            REASON_ACTOR_NOT_MASTER_USER_TYPE)));

    private final IamAuditEventPublisher auditEventPublisher;
    private final byte[] serviceToken;

    /**
     * 创建 BFF 审计 ingress 服务。
     *
     * @param auditEventPublisher 当前事务 Outbox 发布器
     * @param properties          安全审计配置
     * @throws IllegalArgumentException 服务凭据未配置或 UTF-8 字节长度小于 32 时抛出
     */
    public BffTenantSwitchSecurityAuditIngressService(IamAuditEventPublisher auditEventPublisher,
                                                      SecurityAuditProperties properties) {
        if (auditEventPublisher == null) {
            throw new IllegalArgumentException("auditEventPublisher must not be null");
        }
        String configuredToken = properties == null ? null : properties.getBffTenantSwitchIngressServiceToken();
        if (StringUtils.isBlank(configuredToken)) {
            throw new IllegalArgumentException("BFF tenant switch audit ingress service token is required");
        }
        if (configuredToken.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException(
                    "BFF tenant switch audit ingress service token must contain at least 32 bytes");
        }
        this.auditEventPublisher = auditEventPublisher;
        this.serviceToken = configuredToken.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * 校验并持久化一条 BFF 租户切换审计受理记录。
     *
     * @param authorization  服务认证 Header
     * @param idempotencyKey BFF 生成的不可逆幂等键
     * @param command        最小且严格 allowlist 的事件命令
     * @throws SecurityException        服务认证失败时抛出
     * @throws IllegalArgumentException 请求字段不符合合同或包含未登记字段时抛出
     */
    public void accept(String authorization, String idempotencyKey,
                       BffTenantSwitchSecurityAuditEventCommand command) {
        if (!isAuthorized(authorization)) {
            throw new SecurityException("BFF security audit ingress authentication failed");
        }
        String eventId = requiredOpaque(idempotencyKey, "idempotencyKey");
        validate(command);
        String correlationId = optionalCorrelation(command.getCorrelationId());
        IamAuditEventType eventType = IamAuditEventType.of(command.getEventType());
        String reasonCode = command.getReasonCode();
        IamAuditEvent.Builder builder = IamAuditEvent.builderWithEventId(eventId,
                        eventType, IamAuditEventResult.valueOf(command.getResult()))
                .clientId(command.getClientId())
                .actorRef(requiredOpaque(command.getActorRef(), "actor_ref"))
                .attribute(IamAuditAttribute.SOURCE_TENANT_REFERENCE,
                        requiredOpaque(command.getSourceTenantRef(), "source_tenant_ref"))
                .attribute(IamAuditAttribute.TARGET_TENANT_REFERENCE,
                        requiredOpaque(command.getTargetTenantRef(), "target_tenant_ref"));
        if (reasonCode != null) {
            builder.attribute(IamAuditAttribute.REASON_CODE, reasonCode);
        }
        if (correlationId != null) {
            builder.correlationId(correlationId);
        }
        auditEventPublisher.publish(builder.build());
    }

    private boolean isAuthorized(String authorization) {
        if (authorization == null || !authorization.startsWith(AUTHORIZATION_PREFIX)) {
            return false;
        }
        byte[] supplied = authorization.substring(AUTHORIZATION_PREFIX.length()).getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(serviceToken, supplied);
    }

    private void validate(BffTenantSwitchSecurityAuditEventCommand command) {
        if (command == null || StringUtils.isAnyBlank(command.getEventType(), command.getResult(),
                command.getClientId(), command.getActorRef(), command.getSourceTenantRef(),
                command.getTargetTenantRef())) {
            throw new IllegalArgumentException("BFF security audit ingress payload is incomplete");
        }
        if (command.hasUnexpectedFields()) {
            throw new IllegalArgumentException("BFF security audit ingress payload contains unsupported fields");
        }
        IamAuditEventType eventType = IamAuditEventType.of(command.getEventType());
        String result = command.getResult();
        String clientId = command.getClientId();
        String reasonCode = command.getReasonCode();
        if (!CLIENT_ID.matcher(StringUtils.defaultString(clientId)).matches()) {
            throw new IllegalArgumentException("BFF security audit ingress client id is invalid");
        }
        if (EVENT_TYPE.equals(eventType)) {
            if (!RESULT.equals(result) || reasonCode != null
                    || !OauthConstant.APP_ID_MASTER.equals(clientId)) {
                throw new IllegalArgumentException("BFF security audit ingress payload has invalid fixed fields");
            }
            return;
        }
        if (!DENIED_EVENT_TYPE.equals(eventType) || !DENIED_RESULT.equals(result)
                || reasonCode == null || !DENIAL_REASONS.contains(reasonCode)) {
            throw new IllegalArgumentException("BFF security audit ingress payload has invalid fixed fields");
        }
        boolean nonManagementRegistration = REASON_NON_MANAGEMENT_REGISTRATION.equals(reasonCode);
        if (nonManagementRegistration == OauthConstant.APP_ID_MASTER.equals(clientId)) {
            throw new IllegalArgumentException("BFF security audit ingress denial client is inconsistent with reason");
        }
    }

    private static String requiredOpaque(String value, String name) {
        if (value == null || !OPAQUE_REFERENCE.matcher(value).matches()) {
            throw new IllegalArgumentException(name + " must be an opaque reference");
        }
        return value;
    }

    private static String optionalCorrelation(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        if (!CORRELATION_ID.matcher(value).matches()) {
            throw new IllegalArgumentException("correlation_id is invalid");
        }
        return value;
    }
}
