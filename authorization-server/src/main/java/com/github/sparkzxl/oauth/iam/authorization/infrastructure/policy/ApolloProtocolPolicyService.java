package com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy;

import com.github.sparkzxl.iam.core.audit.IamAuditAttribute;
import com.github.sparkzxl.iam.core.audit.IamAuditEvent;
import com.github.sparkzxl.iam.core.audit.IamAuditEventPublisher;
import com.github.sparkzxl.iam.core.audit.IamAuditEventResult;
import com.github.sparkzxl.iam.core.audit.IamAuditEventType;
import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextHolder;
import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.core.observability.CorrelationContext;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.policy.ProtocolPolicyChain;
import com.github.sparkzxl.iam.server.policy.ProtocolPolicyDecision;
import com.github.sparkzxl.iam.server.policy.ProtocolPolicyEvent;
import com.github.sparkzxl.iam.server.policy.ProtocolPolicyRequest;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * <p>
 * Apollo 协议策略灰度执行入口；影子模式只记录差异。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
@EnableConfigurationProperties(ApolloProtocolPolicyProperties.class)
public class ApolloProtocolPolicyService {

    private final ApolloProtocolPolicyProperties properties;
    private final ProtocolPolicyChain policyChain;
    private final IamAuditEventPublisher auditEventPublisher;

    /**
     * ApolloProtocolPolicyService构造器。
     *
     * @param properties           properties参数
     * @param policyChain          策略Chain参数
     * @param auditEventPublishers 审计事件Publishers参数
     */
    public ApolloProtocolPolicyService(ApolloProtocolPolicyProperties properties,
                                       ProtocolPolicyChain policyChain,
                                       IamAuditEventPublisher... auditEventPublishers) {
        this.properties = properties;
        this.policyChain = Objects.requireNonNull(policyChain, "policyChain must not be null");
        this.auditEventPublisher = auditEventPublishers == null || auditEventPublishers.length == 0
                ? IamAuditEventPublisher.NO_OP : Objects.requireNonNull(auditEventPublishers[0],
                "auditEventPublisher must not be null");
    }

    /**
     * 判断是否对指定客户端强制执行最低 ACR。
     *
     * <p>灰度语义：清单为空时暂不强制（保持存量行为）；包含 {@code *} 时全部强制；
     * 其余按 clientId 精确匹配。未命中时最低 ACR 被忽略，但不会降级已达成等级。</p>
     *
     * @param clientId 客户端标识
     * @return 需要强制最低 ACR 时返回 true
     */
    public boolean enforcesMinimumAcr(String clientId) {
        Set<String> allowed = properties.getMinimumAcrAllowedClients();
        if (allowed == null || allowed.isEmpty()) {
            return false;
        }
        if (allowed.contains("*")) {
            return true;
        }
        return StringUtils.isNotBlank(clientId) && allowed.contains(clientId);
    }

    /**
     * 评估。
     *
     * @param event            事件参数
     * @param client           客户端参数
     * @param expectedTenantId expected租户ID
     * @return 处理结果
     */
    public ApolloPolicyDecision evaluate(ProtocolPolicyEvent event, RegisteredClient client,
                                         String expectedTenantId) {
        Optional<OauthContext> currentContext = OauthContextHolder.current();
        String clientId = client == null && currentContext.isPresent()
                ? currentContext.get().clientId() : client == null ? null : client.clientId();
        if (!isPolicyActive(clientId)) {
            return ApolloPolicyDecision.allow();
        }

        TenantId tenantId = currentTenantId()
                .orElse(client == null ? null : tenantIdOf(client.attributes().get("tenant_id")));
        Map<String, Object> attributes = new LinkedHashMap<>();
        if (StringUtils.isNotBlank(expectedTenantId)) {
            attributes.put("expectedTenantId", expectedTenantId);
        }
        ProtocolPolicyDecision decision = policyChain.evaluate(ProtocolPolicyRequest.of(
                event, clientId, tenantId, client, attributes));
        if (decision.isAllowed()) {
            return ApolloPolicyDecision.allow();
        }
        if (properties.isShadowEnabled()) {
            log.warn("SparkIAM policy shadow difference: event={}, policyId={}, clientId={}, tenantId={}, errorCode={}, reason={}",
                    event, decision.policyId(), clientId, tenantId == null ? null : tenantId.value(),
                    decision.errorCode(), decision.reason());
            return ApolloPolicyDecision.shadowDifference(decision);
        }
        log.warn("SparkIAM policy denied request: event={}, policyId={}, clientId={}, tenantId={}, errorCode={}",
                event, decision.policyId(), clientId, tenantId == null ? null : tenantId.value(),
                decision.errorCode());
        publishPolicyDenied(event, client, clientId, tenantId, decision);
        return ApolloPolicyDecision.enforce(decision);
    }

    /**
     * 评估客户端。
     *
     * @param client 客户端参数
     * @return 处理结果
     */
    public ApolloPolicyDecision evaluateClient(RegisteredClient client) {
        return evaluate(ProtocolPolicyEvent.CLIENT_ADMISSION, client, null);
    }

    /**
     * 评估SSO。
     *
     * @param expectedTenantId expected租户ID
     * @return 处理结果
     */
    public ApolloPolicyDecision evaluateSso(String expectedTenantId) {
        return evaluate(ProtocolPolicyEvent.SSO_SESSION, null, expectedTenantId);
    }

    private boolean isPolicyActive(String clientId) {
        return (properties.isEnabled() || properties.isShadowEnabled()) && isClientAllowed(clientId);
    }

    private boolean isClientAllowed(String clientId) {
        return StringUtils.isNotBlank(clientId)
                && properties.getAllowedClients().contains(clientId.trim());
    }

    private Optional<TenantId> currentTenantId() {
        Optional<OauthContext> context = OauthContextHolder.current();
        if (context.isPresent() && context.get().tenantId() != null) {
            return Optional.of(context.get().tenantId());
        }
        return Optional.empty();
    }

    private TenantId tenantIdOf(Object value) {
        if (value == null || StringUtils.isBlank(String.valueOf(value))) {
            return null;
        }
        return TenantId.of(String.valueOf(value));
    }

    private void publishPolicyDenied(ProtocolPolicyEvent policyEvent, RegisteredClient client, String clientId,
                                     TenantId tenantId,
                                     ProtocolPolicyDecision decision) {
        IamAuditEvent.Builder event = IamAuditEvent.builder(IamAuditEventType.POLICY_DENIED,
                        IamAuditEventResult.DENIED)
                .tenantId(tenantId)
                .clientId(clientId)
                .correlationId(CorrelationContext.current())
                .attribute(IamAuditAttribute.POLICY_ID, decision.policyId())
                .attribute(IamAuditAttribute.POLICY_EVENT, policyEvent.name())
                .attribute(IamAuditAttribute.POLICY_DECISION, "DENIED")
                .attribute(IamAuditAttribute.POLICY_EFFECTIVE_SOURCES, "apollo_protocol_policy_chain")
                .attribute(IamAuditAttribute.REASON_CODE, decision.errorCode());
        if (client != null) {
            event.attribute(IamAuditAttribute.CLIENT_AUTHENTICATION_METHOD,
                    client.clientAuthenticationMethod());
        }
        auditEventPublisher.publish(event.build());
    }
}
