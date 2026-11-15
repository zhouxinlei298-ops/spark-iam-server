package com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Arrays;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.iam.authorization.application.sensitive.SensitiveOperationEvidenceTracker;
import com.github.sparkzxl.oauth.sharedkernel.oauth.OauthConstant;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * Redis 承载的敏感操作证据追踪：主体级未消费证据索引 + 消费标记。
 *
 * <p>框架 {@link RedisOperationConfirmationEvidenceStore} 的键只按操作引用摘要组织，
 * 无法按主体枚举未消费证据。本组件在宿主侧维护 {@code subject → 证据键摘要} 集合
 * （与证据同 TTL 量级），供工作租户切换 / 登出时作废该主体全部未消费证据
 * （051 方案 §4.5 B7）；消费标记区分"已消费 / 缺失"两类拒绝（§7 T4）。
 * 只维护索引与标记，不参与证据消费语义。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
@Slf4j
public class RedisSensitiveOperationEvidenceIndex implements SensitiveOperationEvidenceTracker {

    private static final String EVIDENCE_KEY_PREFIX =
            OauthConstant.AUTHORIZATION_CACHE_PREFIX + "sensitive-operation-evidence:";
    private static final String SUBJECT_EVIDENCE_KEY =
            OauthConstant.AUTHORIZATION_CACHE_PREFIX + "sensitive-op:subject-evidence:%s";
    private static final String EVIDENCE_STATE_KEY =
            OauthConstant.AUTHORIZATION_CACHE_PREFIX + "sensitive-op:evidence-state:%s";

    private static final Duration CONSUMED_MARKER_TTL = Duration.ofMinutes(10);

    private final StringRedisTemplate redisTemplate;

    /**
     * 创建证据追踪组件。
     *
     * @param redisTemplate redis 模板
     */
    public RedisSensitiveOperationEvidenceIndex(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void record(String subject, String operationReference, Duration ttl) {
        String subjectKey = subjectKey(subject);
        try {
            redisTemplate.opsForSet().add(subjectKey, evidenceKey(operationReference));
            redisTemplate.expire(subjectKey, ttl.plusMinutes(1));
        } catch (RuntimeException ex) {
            log.warn("Failed to index sensitive operation evidence for subject {}: {}",
                    subject, ex.getMessage());
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void markMinted(String tenantId, String subject, String operationType,
                           String operationReference, String operationHash) {
        writeState(tenantId, subject, operationType, operationReference, "MINTED:" + operationHash);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void markConsumed(String tenantId, String subject, String operationType,
                             String operationReference, String operationHash) {
        writeState(tenantId, subject, operationType, operationReference,
                "CONSUMED:" + operationHash);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String marker(String tenantId, String subject, String operationType,
                         String operationReference) {
        try {
            return redisTemplate.opsForValue().get(stateKey(tenantId, subject, operationType,
                    operationReference));
        } catch (RuntimeException ex) {
            log.warn("Failed to read sensitive operation evidence marker: {}", ex.getMessage());
            return null;
        }
    }

    private void writeState(String tenantId, String subject, String operationType,
                            String operationReference, String value) {
        try {
            redisTemplate.opsForValue().set(stateKey(tenantId, subject, operationType,
                    operationReference), value, CONSUMED_MARKER_TTL);
        } catch (RuntimeException ex) {
            log.warn("Failed to mark sensitive operation evidence state: {}", ex.getMessage());
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void invalidateForSubject(String subject) {
        String subjectKey = subjectKey(subject);
        Set<String> evidenceKeys;
        try {
            evidenceKeys = redisTemplate.opsForSet().members(subjectKey);
        } catch (RuntimeException ex) {
            throw new IllegalStateException("unable to list sensitive operation evidence", ex);
        }
        if (evidenceKeys != null && !evidenceKeys.isEmpty()) {
            try {
                redisTemplate.delete(evidenceKeys);
            } catch (RuntimeException ex) {
                log.warn("Failed to delete sensitive operation evidence for subject {}: {}",
                        subject, ex.getMessage());
            }
        }
        try {
            redisTemplate.delete(Arrays.asList(subjectKey));
        } catch (RuntimeException ex) {
            log.warn("Failed to clear sensitive operation evidence index for subject {}: {}",
                    subject, ex.getMessage());
        }
    }

    private static String subjectKey(String subject) {
        return String.format(SUBJECT_EVIDENCE_KEY, subject);
    }

    private static String stateKey(String tenantId, String subject, String operationType,
                                   String operationReference) {
        return String.format(EVIDENCE_STATE_KEY,
                digest(String.join("|", tenantId, subject, operationType, operationReference)));
    }

    /**
     * 复刻框架证据存储的键形态（前缀 + 引用 SHA-256 摘要），保持与
     * {@link RedisOperationConfirmationEvidenceStore#key(String)} 一致。
     */
    private static String evidenceKey(String operationReference) {
        return EVIDENCE_KEY_PREFIX + digest(operationReference);
    }

    private static String digest(String value) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte item : hash) {
                hex.append(String.format("%02x", item));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }
}
