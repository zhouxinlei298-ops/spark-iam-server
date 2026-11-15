package com.github.sparkzxl.oauth.iam.authorization.application.model;

import lombok.Data;

/**
 * 敏感操作步进知识步结果视图（0013 方案 §3.4：响应仅 { knowledgeVerified: true }）。
 *
 * @author zhouxinlei
 * @since 2026-11-13
 */
@Data
public class SensitiveOperationKnowledgeVO {

    /**
     * 知识步是否已通过；成功即写回挑战 knowledgeVerifiedAt，剩余尝试次数不变。
     */
    private boolean knowledgeVerified;
}
