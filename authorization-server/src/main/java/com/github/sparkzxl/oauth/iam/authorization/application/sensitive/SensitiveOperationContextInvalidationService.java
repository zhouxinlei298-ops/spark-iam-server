package com.github.sparkzxl.oauth.iam.authorization.application.sensitive;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import lombok.extern.slf4j.Slf4j;

/**
 * 敏感操作上下文作废服务（051 方案 §4.5 B7）。
 *
 * <p>供部署内 BFF 在工作租户切换与登出时以服务凭据调用：作废该主体全部活跃挑战与
 * 未消费证据。凭据常量时间比较；作废为尽力而为的清理动作，单键失败不阻断整体。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
@Slf4j
public class SensitiveOperationContextInvalidationService {

    private static final String BEARER_PREFIX = "Bearer ";

    private final SensitiveOperationChallengeStore challengeStore;
    private final SensitiveOperationEvidenceTracker evidenceTracker;
    private final byte[] serviceToken;

    /**
     * 创建上下文作废服务并校验服务凭据。
     *
     * @param challengeStore 挑战存储
     * @param evidenceTracker 证据追踪
     * @param serviceToken   服务凭据；UTF-8 编码后至少 32 字节
     * @throws IllegalArgumentException 服务凭据缺失或过短时抛出
     */
    public SensitiveOperationContextInvalidationService(SensitiveOperationChallengeStore challengeStore,
                                                        SensitiveOperationEvidenceTracker evidenceTracker,
                                                        String serviceToken) {
        if (serviceToken == null || serviceToken.trim().isEmpty()
                || serviceToken.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException(
                    "sensitive operation context invalidation token is required and must contain at least 32 bytes");
        }
        this.challengeStore = challengeStore;
        this.evidenceTracker = evidenceTracker;
        this.serviceToken = serviceToken.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * 常量时间校验 Bearer 服务凭据。
     *
     * @param authorization 认证请求头
     * @return 是否通过
     */
    public boolean authorize(String authorization) {
        if (authorization == null || !authorization.startsWith(BEARER_PREFIX)) {
            return false;
        }
        byte[] supplied = authorization.substring(BEARER_PREFIX.length())
                .getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(serviceToken, supplied);
    }

    /**
     * 作废该主体全部活跃挑战与未消费证据。
     *
     * @param subject 主体
     */
    public void invalidateForSubject(String subject) {
        if (subject == null || subject.trim().isEmpty()) {
            throw new IllegalArgumentException("subject is required");
        }
        challengeStore.invalidateForSubject(subject.trim());
        evidenceTracker.invalidateForSubject(subject.trim());
        log.info("Sensitive operation context invalidated | subject={}", subject.trim());
    }
}
