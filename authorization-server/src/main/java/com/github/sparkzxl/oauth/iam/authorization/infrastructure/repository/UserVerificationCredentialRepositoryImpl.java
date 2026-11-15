package com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.VerificationCredential;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.UserVerificationCredentialRepository;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.UserVerificationCredentialEntity;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.mapper.UserVerificationCredentialMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 用户附加验证凭据仓储的 MyBatis 适配器。
 * </p>
 * <p>
 * 唯一实例约束下的“覆盖或新建”待确认绑定、以及激活 / 失败 / 成功 / 停用的条件更新都在本层完成；
 * 未命中条件更新时返回 {@code false}，由应用层或 Handler fail-closed。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
@Repository
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class UserVerificationCredentialRepositoryImpl implements UserVerificationCredentialRepository {

    private final UserVerificationCredentialMapper credentialMapper;

    /**
     * 创建附加验证凭据仓储适配器。
     *
     * @param credentialMapper 凭据 Mapper
     * @throws IllegalArgumentException Mapper 为空时抛出
     */
    public UserVerificationCredentialRepositoryImpl(UserVerificationCredentialMapper credentialMapper) {
        this.credentialMapper = Objects.requireNonNull(credentialMapper, "credentialMapper must not be null");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<VerificationCredential> findByUser(String tenantId, long userId) {
        return credentialMapper.selectList(new LambdaQueryWrapper<UserVerificationCredentialEntity>()
                        .eq(UserVerificationCredentialEntity::getTenantId, tenantId)
                        .eq(UserVerificationCredentialEntity::getUserId, userId)
                        .orderByAsc(UserVerificationCredentialEntity::getVerificationMethod))
                .stream().map(UserVerificationCredentialRepositoryImpl::toDomain).collect(Collectors.toList());
    }

    /** {@inheritDoc} */
    @Override
    public List<VerificationCredential> findForManagementByUser(String tenantId, long userId) {
        return credentialMapper.selectList(new LambdaQueryWrapper<UserVerificationCredentialEntity>()
                        .eq(UserVerificationCredentialEntity::getTenantId, tenantId)
                        .eq(UserVerificationCredentialEntity::getUserId, userId)
                        .orderByAsc(UserVerificationCredentialEntity::getVerificationMethod).last(QueryLimiter.listLimitSql()))
                .stream().map(UserVerificationCredentialRepositoryImpl::toDomain).collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<VerificationCredential> findActive(String tenantId, long userId, String method) {
        return Optional.ofNullable(credentialMapper.findActive(tenantId, userId, method))
                .map(UserVerificationCredentialRepositoryImpl::toDomain);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<VerificationCredential> findActiveForStepUp(String tenantId, long userId, String method) {
        return Optional.ofNullable(credentialMapper.findActiveForStepUp(tenantId, userId, method))
                .map(UserVerificationCredentialRepositoryImpl::toDomain);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<VerificationCredential> findInstance(String tenantId, long userId, String method,
                                                         String instanceId) {
        return Optional.ofNullable(credentialMapper.findInstance(tenantId, userId, method, instanceId))
                .map(UserVerificationCredentialRepositoryImpl::toDomain);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void savePendingSecret(String tenantId, long userId, String method, String instanceId,
                                  String secretCiphertext, String displayName, Instant now) {
        LocalDateTime timestamp = timestamp(now);
        int updated = credentialMapper.resetPendingEnrollment(tenantId, userId, method, instanceId,
                secretCiphertext, displayName, timestamp);
        if (updated == 1) {
            return;
        }
        UserVerificationCredentialEntity entity = new UserVerificationCredentialEntity()
                .setTenantId(tenantId)
                .setUserId(userId)
                .setInstanceId(instanceId)
                .setVerificationMethod(method)
                .setStatus(VerificationCredential.STATUS_DISABLED)
                .setDisplayName(displayName)
                .setSecretCiphertext(secretCiphertext)
                .setFailureCount(0)
                .setCreatedAt(timestamp)
                .setUpdatedAt(timestamp);
        if (credentialMapper.insert(entity) != 1) {
            throw new IllegalStateException("Verification credential was not persisted");
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void savePendingTarget(String tenantId, long userId, String method, String instanceId,
                                  String targetCiphertext, String targetMasked, String displayName, Instant now) {
        LocalDateTime timestamp = timestamp(now);
        int updated = credentialMapper.resetPendingTargetEnrollment(tenantId, userId, method, instanceId,
                targetCiphertext, targetMasked, displayName, timestamp);
        if (updated == 1) {
            return;
        }
        UserVerificationCredentialEntity entity = new UserVerificationCredentialEntity()
                .setTenantId(tenantId)
                .setUserId(userId)
                .setInstanceId(instanceId)
                .setVerificationMethod(method)
                .setStatus(VerificationCredential.STATUS_DISABLED)
                .setDisplayName(displayName)
                .setTargetCiphertext(targetCiphertext)
                .setTargetMasked(targetMasked)
                .setFailureCount(0)
                .setCreatedAt(timestamp)
                .setUpdatedAt(timestamp);
        if (credentialMapper.insert(entity) != 1) {
            throw new IllegalStateException("Verification credential was not persisted");
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean activatePending(long id, Instant now) {
        return credentialMapper.activatePending(id, timestamp(now)) == 1;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean recordFailure(String tenantId, long id, Instant now) {
        return credentialMapper.recordFailure(tenantId, id, timestamp(now)) == 1;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean recordSuccess(String tenantId, long id, Instant now) {
        return credentialMapper.recordSuccess(tenantId, id, timestamp(now)) == 1;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean recordFailureForStepUp(String tenantId, long id, Instant now) {
        return credentialMapper.recordFailureForStepUp(tenantId, id, timestamp(now)) == 1;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean recordSuccessForStepUp(String tenantId, long id, Instant now) {
        return credentialMapper.recordSuccessForStepUp(tenantId, id, timestamp(now)) == 1;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean disable(String tenantId, long userId, String method, String instanceId, Instant now) {
        return credentialMapper.disable(tenantId, userId, method, instanceId, timestamp(now)) == 1;
    }

    private static LocalDateTime timestamp(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneId.systemDefault());
    }

    private static VerificationCredential toDomain(UserVerificationCredentialEntity entity) {
        return new VerificationCredential(entity.getId(), entity.getTenantId(),
                entity.getUserId() == null ? 0L : entity.getUserId(), entity.getVerificationMethod(),
                entity.getInstanceId(), entity.getStatus(), entity.getDisplayName(), entity.getSecretCiphertext(),
                entity.getTargetCiphertext(), entity.getTargetMasked(), entity.getVerifiedAt(),
                entity.getLastUsedAt(), entity.getFailureCount() == null ? 0 : entity.getFailureCount(),
                entity.getLockedUntil());
    }
}
