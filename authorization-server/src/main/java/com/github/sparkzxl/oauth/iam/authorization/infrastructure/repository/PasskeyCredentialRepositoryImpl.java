package com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.PasskeyCredential;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.PasskeyCredentialRepository;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.PasskeyCredentialEntity;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.mapper.PasskeyCredentialMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * Passkey 凭据仓储的 MyBatis 适配器。
 * </p>
 * <p>
 * 持久化实体、查询包装器与时间列转换都限制在本层；对外只返回领域聚合。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
@Repository
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class PasskeyCredentialRepositoryImpl implements PasskeyCredentialRepository {

    private final PasskeyCredentialMapper credentialMapper;

    /**
     * 创建 Passkey 凭据仓储适配器。
     *
     * @param credentialMapper 凭据 Mapper
     * @throws IllegalArgumentException Mapper 为空时抛出
     */
    public PasskeyCredentialRepositoryImpl(PasskeyCredentialMapper credentialMapper) {
        this.credentialMapper = Objects.requireNonNull(credentialMapper, "credentialMapper must not be null");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<PasskeyCredential> findByUser(String tenantId, long userId) {
        List<PasskeyCredentialEntity> passkeyCredentialEntityList = credentialMapper.selectList(new LambdaQueryWrapper<PasskeyCredentialEntity>()
                .eq(PasskeyCredentialEntity::getTenantId, tenantId)
                .eq(PasskeyCredentialEntity::getUserId, userId)
                .orderByDesc(PasskeyCredentialEntity::getLastUsedAt));
        return passkeyCredentialEntityList
                .stream()
                .map(PasskeyCredentialRepositoryImpl::toDomain)
                .collect(Collectors.toList());
    }

    /** {@inheritDoc} */
    @Override
    public List<PasskeyCredential> findActiveByUser(String tenantId, long userId) {
        List<PasskeyCredentialEntity> passkeyCredentialEntityList = credentialMapper.selectList(new LambdaQueryWrapper<PasskeyCredentialEntity>()
                .eq(PasskeyCredentialEntity::getTenantId, tenantId)
                .eq(PasskeyCredentialEntity::getUserId, userId)
                .eq(PasskeyCredentialEntity::getStatus, PasskeyCredential.STATUS_ACTIVE)
                .orderByDesc(PasskeyCredentialEntity::getLastUsedAt));
        return passkeyCredentialEntityList
                .stream()
                .map(PasskeyCredentialRepositoryImpl::toDomain)
                .collect(Collectors.toList());
    }

    /** {@inheritDoc} */
    @Override
    public List<PasskeyCredential> findActiveByUserForStepUp(String tenantId, long userId) {
        return credentialMapper.selectActiveByUserForStepUp(tenantId, userId)
                .stream()
                .map(PasskeyCredentialRepositoryImpl::toDomain)
                .collect(Collectors.toList());
    }

    /** {@inheritDoc} */
    @Override
    public List<PasskeyCredential> findForManagementByUser(String tenantId, long userId) {
        List<PasskeyCredentialEntity> passkeyCredentialEntityList = credentialMapper.selectList(new LambdaQueryWrapper<PasskeyCredentialEntity>()
                .eq(PasskeyCredentialEntity::getTenantId, tenantId)
                .eq(PasskeyCredentialEntity::getUserId, userId)
                .in(PasskeyCredentialEntity::getStatus, PasskeyCredential.STATUS_ACTIVE, PasskeyCredential.STATUS_DISABLED)
                .orderByDesc(PasskeyCredentialEntity::getLastUsedAt).last(QueryLimiter.listLimitSql()));
        return passkeyCredentialEntityList
                .stream()
                .map(PasskeyCredentialRepositoryImpl::toDomain)
                .collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<PasskeyCredential> findByCredentialId(String tenantId, long userId, String credentialId) {
        PasskeyCredentialEntity entity = credentialMapper.selectOne(new LambdaQueryWrapper<PasskeyCredentialEntity>()
                .eq(PasskeyCredentialEntity::getTenantId, tenantId)
                .eq(PasskeyCredentialEntity::getUserId, userId)
                .eq(PasskeyCredentialEntity::getCredentialId, credentialId));
        return Optional.ofNullable(entity).map(PasskeyCredentialRepositoryImpl::toDomain);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean rename(long id, String tenantId, long userId, String deviceName, Instant now) {
        return credentialMapper.updateDeviceName(id, tenantId, userId, deviceName, timestamp(now)) == 1;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean existsActiveByTenant(String tenantId) {
        return tenantId != null && !tenantId.trim().isEmpty()
                && credentialMapper.countActiveByTenantId(tenantId.trim()) > 0;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<String> findStatusByCredentialId(String tenantId, String credentialId) {
        if (tenantId == null || tenantId.trim().isEmpty()
                || credentialId == null || credentialId.trim().isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(
                credentialMapper.selectStatusByCredentialId(tenantId.trim(), credentialId.trim()));
    }

    private static LocalDateTime timestamp(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneId.systemDefault());
    }

    private static PasskeyCredential toDomain(PasskeyCredentialEntity entity) {
        return new PasskeyCredential(entity.getId(), entity.getTenantId(),
                entity.getUserId() == null ? 0L : entity.getUserId(), entity.getCredentialId(),
                entity.getDeviceName(), entity.getRpId(), entity.getStatus(), entity.getLastUsedAt(),
                entity.getCreatedAt(),
                Boolean.TRUE.equals(entity.getBackupEligible()), Boolean.TRUE.equals(entity.getBackupState()),
                Boolean.TRUE.equals(entity.getCloneWarning()), entity.getAaguid(), entity.getAttestationType(),
                entity.getAttestationFormat(), entity.getTransports(), entity.getCloneWarningAt());
    }
}
