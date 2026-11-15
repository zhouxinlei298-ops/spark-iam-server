package com.github.sparkzxl.oauth.administration.platform.application.service;

import java.time.LocalDateTime;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.FlowResolutionAuditRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.FlowResolutionAudit;
import org.springframework.stereotype.Service;

/**
 * 运行时 Flow解析审计记录器。
 *
 * <p>区别于生成的 CRUD {@code FlowResolutionAuditService}，
 * 本类专供运行时解析器写入审计，采用 best-effort 策略（写入失败不影响解析）。</p>
 *
 * @author zhouxinlei
 * @since 2026-08-02
 */
@Slf4j
@Service
public class FlowResolutionAuditRecorder {

    private final FlowResolutionAuditRepository auditRepository;

    /**
     * FlowResolutionAuditRecorder构造器。
     *
     * @param auditRepository 审计Repository参数
     */
    public FlowResolutionAuditRecorder(FlowResolutionAuditRepository auditRepository) {
        this.auditRepository = auditRepository;
    }

    /**
     * 记录一条解析审计（best-effort，失败不影响解析）。
     *
     * @param tenantId  租户ID
     * @param clientId  客户端ID
     * @param flowType  流程类型参数
     * @param source    来源参数
     * @param flowKey   流程键参数
     * @param version   版本号
     * @param result    结果参数
     * @param reason    reason参数
     * @param requestId 请求ID
     */
    public void record(String tenantId, String clientId, String flowType,
                       String source, String flowKey, Integer version,
                       String result, String reason, String requestId) {
        try {
            FlowResolutionAudit audit = new FlowResolutionAudit()
                    .setTenantId(tenantId)
                    .setClientId(clientId)
                    .setFlowType(flowType)
                    .setSource(source)
                    .setFlowKey(flowKey)
                    .setVersion(version)
                    .setResult(result)
                    .setReason(reason)
                    .setRequestId(requestId)
                    .setCreatedAt(LocalDateTime.now());
            auditRepository.save(audit);
        } catch (Exception e) {
            log.warn("Failed to record flow resolution audit: flowType={}, source={}, result={}",
                    flowType, source, result, e);
        }
    }
}
