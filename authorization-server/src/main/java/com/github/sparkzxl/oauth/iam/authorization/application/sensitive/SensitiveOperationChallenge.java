package com.github.sparkzxl.oauth.iam.authorization.application.sensitive;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * 敏感操作步进挑战。
 *
 * <p>挑战绑定工作租户 + 主体 + 场景 + 操作引用 + 参数哈希；验证成功即焚，
 * 同 (租户, 主体, 场景, 引用) 活跃挑战唯一。Redis 内容不含验证码、手机号或任何 secret。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
public class SensitiveOperationChallenge {

    private final String challengeId;
    private final String tenantId;
    private final String subject;
    private final String operationType;
    private final String operationReference;
    private final Map<String, String> params;
    private final String operationHash;
    private final Set<String> methods;
    private final String defaultMethod;
    private final String summary;
    private final Instant createdAt;
    private final Instant expiresAt;
    /**
     * 密码再验证通过时间；null=本挑战尚未完成知识步（0013 方案 §3.2）。
     */
    private final Instant knowledgeVerifiedAt;

    /**
     * 创建步进挑战（知识步未验证）。
     *
     * @param challengeId        挑战标识
     * @param tenantId           工作租户（挑战键绑定）
     * @param subject            主体
     * @param operationType      场景名称
     * @param operationReference 操作引用
     * @param params             归一后的请求参数
     * @param operationHash      操作哈希
     * @param methods            可用验证方法
     * @param defaultMethod      默认验证方法
     * @param summary            展示摘要
     * @param createdAt          创建时间
     * @param expiresAt          过期时间
     */
    public SensitiveOperationChallenge(String challengeId, String tenantId, String subject,
                                       String operationType, String operationReference,
                                       Map<String, String> params, String operationHash,
                                       Set<String> methods, String defaultMethod, String summary,
                                       Instant createdAt, Instant expiresAt) {
        this(challengeId, tenantId, subject, operationType, operationReference, params,
                operationHash, methods, defaultMethod, summary, createdAt, expiresAt, null);
    }

    /**
     * 创建步进挑战。
     *
     * @param knowledgeVerifiedAt 密码再验证通过时间；null=未验证（旧挑战 JSON 缺字段按 null 反序列化）
     */
    public SensitiveOperationChallenge(String challengeId, String tenantId, String subject,
                                       String operationType, String operationReference,
                                       Map<String, String> params, String operationHash,
                                       Set<String> methods, String defaultMethod, String summary,
                                       Instant createdAt, Instant expiresAt,
                                       Instant knowledgeVerifiedAt) {
        this.challengeId = requireText(challengeId, "challengeId");
        this.tenantId = requireText(tenantId, "tenantId");
        this.subject = requireText(subject, "subject");
        this.operationType = requireText(operationType, "operationType");
        this.operationReference = requireText(operationReference, "operationReference");
        this.params = params == null ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(params));
        this.operationHash = requireText(operationHash, "operationHash");
        this.methods = Collections.unmodifiableSet(new LinkedHashSet<>(methods));
        this.defaultMethod = requireText(defaultMethod, "defaultMethod");
        this.summary = summary == null ? "" : summary;
        this.createdAt = createdAt == null ? Instant.now() : createdAt;
        this.expiresAt = expiresAt;
        this.knowledgeVerifiedAt = knowledgeVerifiedAt;
    }

    /**
     * 知识步验证通过后的派生挑战（不可变，写回经存储层 CAS）。
     *
     * @param verifiedAt 密码再验证通过时间
     * @return 携带 knowledgeVerifiedAt 的新挑战实例
     */
    public SensitiveOperationChallenge withKnowledgeVerifiedAt(Instant verifiedAt) {
        return new SensitiveOperationChallenge(challengeId, tenantId, subject, operationType,
                operationReference, params, operationHash, methods, defaultMethod, summary,
                createdAt, expiresAt, verifiedAt);
    }

    private static String requireText(String value, String name) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value.trim();
    }

    public String getChallengeId() {
        return challengeId;
    }

    public String getTenantId() {
        return tenantId;
    }

    public String getSubject() {
        return subject;
    }

    public String getOperationType() {
        return operationType;
    }

    public String getOperationReference() {
        return operationReference;
    }

    public Map<String, String> getParams() {
        return params;
    }

    public String getOperationHash() {
        return operationHash;
    }

    public Set<String> getMethods() {
        return methods;
    }

    public String getDefaultMethod() {
        return defaultMethod;
    }

    public String getSummary() {
        return summary;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getKnowledgeVerifiedAt() {
        return knowledgeVerifiedAt;
    }
}
