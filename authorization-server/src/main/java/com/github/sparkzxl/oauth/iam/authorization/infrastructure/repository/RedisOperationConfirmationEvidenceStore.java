package com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.server.operation.OperationConfirmationEvidence;
import com.github.sparkzxl.iam.server.operation.OperationConfirmationEvidenceStore;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import com.github.sparkzxl.oauth.sharedkernel.oauth.OauthConstant;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * 将宿主敏感操作证据适配到框架通用 Redis 实现。
 *
 * <p>通用的一次性消费、绑定校验、损坏记录与基础设施故障语义由
 * {@link com.github.sparkzxl.iam.redis.operation.RedisOperationConfirmationEvidenceStore} 提供；
 * 宿主只负责绑定部署级 key 前缀以保持既有 Redis 布局兼容。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-05
 */
public class RedisOperationConfirmationEvidenceStore implements OperationConfirmationEvidenceStore {

    /** 既有宿主 key 前缀；不得随实现提取改变，否则在线证据失效。 */
    static final String KEY_PREFIX = OauthConstant.AUTHORIZATION_CACHE_PREFIX + "sensitive-operation-evidence:";

    private final com.github.sparkzxl.iam.redis.operation.RedisOperationConfirmationEvidenceStore delegate;

    /**
     * 使用系统时钟创建存储。
     *
     * @param redisTemplate redis 模板
     * @param objectMapper  JSON 序列化器
     */
    public RedisOperationConfirmationEvidenceStore(StringRedisTemplate redisTemplate,
                                                   ObjectMapper objectMapper) {
        this(redisTemplate, objectMapper, Clock.systemUTC());
    }

    /**
     * 使用显式时钟创建存储。
     *
     * @param redisTemplate redis 模板
     * @param objectMapper  JSON 序列化器
     * @param clock         时间源
     */
    public RedisOperationConfirmationEvidenceStore(StringRedisTemplate redisTemplate,
                                                   ObjectMapper objectMapper, Clock clock) {
        this.delegate = new com.github.sparkzxl.iam.redis.operation
                .RedisOperationConfirmationEvidenceStore(redisTemplate, objectMapper,
                KEY_PREFIX, clock);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void save(OperationConfirmationEvidence evidence) {
        delegate.save(evidence);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<OperationConfirmationEvidence> consume(TenantId tenantId, String subject,
                                                           String operationType, String operationReference,
                                                           String operationHash, Instant now) {
        return delegate.consume(tenantId, subject, operationType, operationReference, operationHash, now);
    }
}
