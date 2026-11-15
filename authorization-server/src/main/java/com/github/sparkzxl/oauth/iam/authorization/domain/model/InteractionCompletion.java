package com.github.sparkzxl.oauth.iam.authorization.domain.model;

import java.util.Objects;

/**
 * 交互完成回执。
 *
 * <p>通用协议侧能力：交互以已认证身份完成时记录一次「谁在哪个交互里完成了授权」，
 * 供部署内可信网关在响应出站前执行统一策略。不含任何业务语义，也不含认证材料；
 * 领域模型保持框架无关，序列化由基础设施适配。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-30
 */
public final class InteractionCompletion {

    private final String interactionId;
    private final String subject;
    private final String tenantId;
    private final String clientId;

    /**
     * 创建交互完成回执。
     *
     * @param interactionId 交互标识
     * @param subject       已认证主体
     * @param tenantId      主体租户
     * @param clientId      被授权客户端
     */
    public InteractionCompletion(
            String interactionId, String subject, String tenantId, String clientId) {
        this.interactionId = Objects.requireNonNull(interactionId, "interactionId must not be null");
        this.subject = Objects.requireNonNull(subject, "subject must not be null");
        this.tenantId = Objects.requireNonNull(tenantId, "tenantId must not be null");
        this.clientId = clientId;
    }

    public String interactionId() {
        return interactionId;
    }

    public String subject() {
        return subject;
    }

    public String tenantId() {
        return tenantId;
    }

    public String clientId() {
        return clientId;
    }
}
