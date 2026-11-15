package com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.RecoveryCode;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.VerificationDigest;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.RecoveryCodeRepository;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.RecoveryCodeEntity;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.mapper.RecoveryCodeMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 恢复码仓储的 MyBatis 适配器。
 * </p>
 * <p>
 * 先撤销历史未使用恢复码，再写入新摘要；消费走条件更新，保证同一行只能被一次性消费。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
@Repository
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class RecoveryCodeRepositoryImpl implements RecoveryCodeRepository {

    private final RecoveryCodeMapper recoveryCodeMapper;

    /**
     * 创建恢复码仓储适配器。
     *
     * @param recoveryCodeMapper 恢复码 Mapper
     * @throws IllegalArgumentException Mapper 为空时抛出
     */
    public RecoveryCodeRepositoryImpl(RecoveryCodeMapper recoveryCodeMapper) {
        this.recoveryCodeMapper = Objects.requireNonNull(recoveryCodeMapper, "recoveryCodeMapper must not be null");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void replaceActiveCodes(String tenantId, long userId, List<VerificationDigest> digests, Instant now) {
        if (digests == null || digests.isEmpty()) {
            throw new IllegalArgumentException("recovery code digests must not be empty");
        }
        LocalDateTime timestamp = timestamp(now);
        recoveryCodeMapper.disableActive(tenantId, userId);
        for (VerificationDigest digest : digests) {
            RecoveryCodeEntity entity = new RecoveryCodeEntity()
                    .setTenantId(tenantId)
                    .setUserId(userId)
                    .setCodeHash(digest.value())
                    .setStatus(RecoveryCode.STATUS_ACTIVE)
                    .setCreatedAt(timestamp);
            if (recoveryCodeMapper.insert(entity) != 1) {
                throw new IllegalStateException("Recovery code was not persisted");
            }
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int revokeActive(String tenantId, long userId) {
        return recoveryCodeMapper.disableActive(tenantId, userId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int countActive(String tenantId, long userId) {
        return recoveryCodeMapper.countActive(tenantId, userId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean consumeActive(String tenantId, long userId, VerificationDigest digest, Instant now) {
        return recoveryCodeMapper.consumeActive(tenantId, userId, digest.value(), timestamp(now)) == 1;
    }

    private static LocalDateTime timestamp(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneId.systemDefault());
    }
}
