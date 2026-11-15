package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.github.sparkzxl.security.keyring.api.SocialSubjectHasher;
import org.springframework.stereotype.Service;

/**
 * 社交主体Hmac服务。
 *
 * @author zhouxinlei
 * @see com.github.sparkzxl.security.keyring.infrastructure.runtime.SecurityKeyringConfiguration
 * @since 2026-10-07
 */
@Service
public class SocialSubjectHmacService {
    private final SocialSubjectHasher hasher;

    /**
     * 装配 social subject 的用途服务。
     *
     * @param hasher 不暴露材料的版本化 HMAC 服务
     */
    public SocialSubjectHmacService(SocialSubjectHasher hasher) {
        this.hasher = hasher;
    }

    /**
     * 生成 subject 查询摘要并核对既有列容量；过长 metadata 失败关闭。
     *
     * @param providerUserId 上游 subject，禁止记录
     * @return 可存入既有 CHAR(64) 的 k1 引用
     */
    public String digest(String providerUserId) {
        if (providerUserId == null || providerUserId.isEmpty()) {
            throw new IllegalArgumentException("Provider subject is required");
        }
        String digest = hasher.hash(providerUserId);
        // 本阶段不迁移现有 CHAR(64) 存储。遇到不兼容元数据时直接拒绝，而不是截断已认证的 keyId/version 信封或静默改变格式。
        if (digest.length() > 64) {
            throw new IllegalStateException(
                    "Social subject HMAC exceeds registered schema capacity");
        }
        return digest;
    }

    /**
     * 返回新绑定记录所需的当前材料版本。
     *
     * @return 当前 ACTIVE 用途的正整数写入版本
     */
    public int currentKeyVersion() {
        return hasher.writeVersion();
    }
}
