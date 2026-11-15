package com.github.sparkzxl.oauth.administration.shared.application.port;

/**
 * 敏感操作执行凭据：证据消费结果与审计引用的载体。
 *
 * <p>由守卫端口实现创建，调用方经 {@link SensitiveOperationGuardPort#executeAndReport}
 * 原样回传以补 EXECUTED 审计；调用方不解读内部字段。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
public final class SensitiveOperationExecutionTicket {

    private final String operationType;
    private final String operationReference;
    private final String workTenant;
    private final String subject;
    private final String clientId;
    private final String policyVersion;
    private final boolean bypassExecution;

    /**
     * 创建执行凭据（默认经完整 step-up 验证，非豁免执行）。
     *
     * @param operationType      场景名
     * @param operationReference 操作引用
     * @param workTenant         工作租户
     * @param subject            主体
     * @param clientId           客户端
     * @param policyVersion      策略版本
     */
    public SensitiveOperationExecutionTicket(String operationType, String operationReference,
                                             String workTenant, String subject, String clientId,
                                             String policyVersion) {
        this(operationType, operationReference, workTenant, subject, clientId, policyVersion, false);
    }

    /**
     * 创建执行凭据。
     *
     * @param bypassExecution 总开关豁免执行标记（spark-iam.sensitive-operation.enabled=false
     *                        时跳过证据消费直接放行，EXECUTED 审计据此标记事后可辨识，0013 D7）
     */
    public SensitiveOperationExecutionTicket(String operationType, String operationReference,
                                             String workTenant, String subject, String clientId,
                                             String policyVersion, boolean bypassExecution) {
        this.operationType = operationType;
        this.operationReference = operationReference;
        this.workTenant = workTenant;
        this.subject = subject;
        this.clientId = clientId;
        this.policyVersion = policyVersion;
        this.bypassExecution = bypassExecution;
    }

    public boolean isBypassExecution() {
        return bypassExecution;
    }

    public String getOperationType() {
        return operationType;
    }

    public String getOperationReference() {
        return operationReference;
    }

    public String getWorkTenant() {
        return workTenant;
    }

    public String getSubject() {
        return subject;
    }

    public String getClientId() {
        return clientId;
    }

    public String getPolicyVersion() {
        return policyVersion;
    }
}
