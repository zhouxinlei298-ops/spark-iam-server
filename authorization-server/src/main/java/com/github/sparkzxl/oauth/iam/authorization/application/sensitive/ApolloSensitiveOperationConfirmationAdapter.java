package com.github.sparkzxl.oauth.iam.authorization.application.sensitive;

import com.github.sparkzxl.iam.core.assurance.FactorEvidence;
import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.server.adaptive.AdaptiveAuthenticationDecision;
import com.github.sparkzxl.iam.server.adaptive.AdaptiveAuthenticationRequest;
import com.github.sparkzxl.iam.server.adaptive.FailClosedAdaptiveAuthenticationPolicy;
import com.github.sparkzxl.iam.server.operation.OperationConfirmationEvidence;
import com.github.sparkzxl.iam.server.operation.OperationConfirmationEvidenceStore;
import com.github.sparkzxl.iam.server.operation.SensitiveOperation;
import com.github.sparkzxl.iam.server.operation.SensitiveOperationConfirmationService;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.Optional;

/**
 * Apollo 宿主敏感操作最小消费闭环。
 *
 * <p>自适应决策非 ALLOW、策略缺失/异常、方法不可达或确认失败都会 fail-closed。
 * 该类只暴露确认与一次性消费边界，不调用任何具体工单或破坏性业务执行器。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-05
 */
public class ApolloSensitiveOperationConfirmationAdapter {

    private final FailClosedAdaptiveAuthenticationPolicy adaptivePolicy;
    private final SensitiveOperationConfirmationService confirmationService;
    private final OperationConfirmationEvidenceStore evidenceStore;

    /**
     * ApolloSensitiveOperationConfirmationAdapter构造器。
     *
     * @param adaptivePolicy      adaptive策略参数
     * @param confirmationService confirmation服务参数
     * @param evidenceStore       evidenceStore参数
     */
    public ApolloSensitiveOperationConfirmationAdapter(FailClosedAdaptiveAuthenticationPolicy adaptivePolicy,
                                                       SensitiveOperationConfirmationService confirmationService,
                                                       OperationConfirmationEvidenceStore evidenceStore) {
        this.adaptivePolicy = adaptivePolicy;
        this.confirmationService = confirmationService;
        this.evidenceStore = evidenceStore;
    }

    /**
     * 确认。
     *
     * @param operation       operation参数
     * @param identity        身份参数
     * @param evidence        evidence参数
     * @param adaptiveRequest adaptive请求参数
     * @return 处理结果
     */
    public OperationConfirmationEvidence confirm(SensitiveOperation operation,
                                                 AuthenticatedIdentity identity,
                                                 Collection<FactorEvidence> evidence,
                                                 AdaptiveAuthenticationRequest adaptiveRequest) {
        AdaptiveAuthenticationDecision decision = adaptivePolicy.decide(adaptiveRequest);
        if (decision == null
                || AdaptiveAuthenticationDecision.Decision.ALLOW != decision.decision()) {
            throw new IllegalArgumentException("adaptive authentication did not allow confirmation");
        }
        return confirmationService.confirm(operation, identity, evidence);
    }

    /**
     * 消费执行。
     *
     * @param tenantId           租户ID
     * @param subject            主体参数
     * @param operationType      operation类型参数
     * @param operationReference operationReference参数
     * @param operationHash      operationHash参数
     * @return 查询结果，可能为空
     */
    public Optional<OperationConfirmationEvidence> consumeForExecution(TenantId tenantId, String subject,
                                                                       String operationType,
                                                                       String operationReference,
                                                                       String operationHash) {
        return evidenceStore.consume(tenantId, subject, operationType, operationReference,
                operationHash, Instant.now());
    }
}
