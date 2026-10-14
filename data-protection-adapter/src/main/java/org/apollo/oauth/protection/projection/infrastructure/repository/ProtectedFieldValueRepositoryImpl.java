package org.apollo.oauth.protection.projection.infrastructure.repository;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import org.apache.commons.collections4.CollectionUtils;
import org.apollo.oauth.protection.projection.domain.repository.ProtectedFieldValueRepository;
import org.apollo.oauth.protection.projection.infrastructure.entity.ProtectedFieldValue;
import org.apollo.oauth.protection.projection.infrastructure.mapper.ProtectedFieldValueMapper;
import org.springframework.stereotype.Repository;

/**
 * 保护字段值仓储实现。
 *
 * @author zhouxinlei
 * @since 2026-08-14
 */
@Repository
@InterceptorIgnore(tenantLine = "true")
public class ProtectedFieldValueRepositoryImpl extends ServiceImpl<ProtectedFieldValueMapper, ProtectedFieldValue>
        implements ProtectedFieldValueRepository {

    /**
     * {@inheritDoc}
     */
    @Override
    public ProtectedFieldValue get(String tenantId, String ownerType, Long ownerId, String fieldCode) {
        return getOne(new LambdaQueryWrapper<ProtectedFieldValue>().eq(ProtectedFieldValue::getTenantId, tenantId)
                .eq(ProtectedFieldValue::getOwnerType, ownerType).eq(ProtectedFieldValue::getFieldCode, fieldCode)
                .eq(ProtectedFieldValue::getOwnerId, ownerId));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ProtectedFieldValue> list(String tenantId, String ownerType, Collection<Long> ownerIds, String fieldCode) {
        if (CollectionUtils.isEmpty(ownerIds)) {
            return Collections.emptyList();
        }
        return list(new LambdaQueryWrapper<ProtectedFieldValue>().eq(ProtectedFieldValue::getTenantId, tenantId)
                .eq(ProtectedFieldValue::getOwnerType, ownerType).eq(ProtectedFieldValue::getFieldCode, fieldCode)
                .in(ProtectedFieldValue::getOwnerId, ownerIds));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ProtectedFieldValue> list(String tenantId, String ownerType, Collection<Long> ownerIds) {
        if (CollectionUtils.isEmpty(ownerIds)) {
            return Collections.emptyList();
        }
        return list(new LambdaQueryWrapper<ProtectedFieldValue>().eq(ProtectedFieldValue::getTenantId, tenantId)
                .eq(ProtectedFieldValue::getOwnerType, ownerType).in(ProtectedFieldValue::getOwnerId, ownerIds));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ProtectedFieldValue> listByEqIdx(String tenantId, String ownerType, String fieldCode, String eqIdx) {
        return list(new LambdaQueryWrapper<ProtectedFieldValue>().eq(ProtectedFieldValue::getTenantId, tenantId)
                .eq(ProtectedFieldValue::getOwnerType, ownerType).eq(ProtectedFieldValue::getFieldCode, fieldCode)
                .eq(ProtectedFieldValue::getEqIdx, eqIdx));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public long countByScope(String tenantId, String ownerType, String fieldCode) {
        return count(scopeQuery(tenantId, ownerType, fieldCode));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public long countCompleteByScope(String tenantId, String ownerType, String fieldCode) {
        return count(scopeQuery(tenantId, ownerType, fieldCode)
                .isNotNull(ProtectedFieldValue::getEqIdx).ne(ProtectedFieldValue::getEqIdx, "")
                .isNotNull(ProtectedFieldValue::getMaskedValue).ne(ProtectedFieldValue::getMaskedValue, "")
                .isNotNull(ProtectedFieldValue::getKeyVersion).gt(ProtectedFieldValue::getKeyVersion, 0)
                .isNotNull(ProtectedFieldValue::getProfileVersion).gt(ProtectedFieldValue::getProfileVersion, 0)
                .isNotNull(ProtectedFieldValue::getIndexKeyVersion));
    }

    private LambdaQueryWrapper<ProtectedFieldValue> scopeQuery(String tenantId, String ownerType, String fieldCode) {
        return new LambdaQueryWrapper<ProtectedFieldValue>().eq(ProtectedFieldValue::getTenantId, tenantId)
                .eq(ProtectedFieldValue::getOwnerType, ownerType).eq(ProtectedFieldValue::getFieldCode, fieldCode);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean replace(ProtectedFieldValue value) {
        ProtectedFieldValue existing = get(value.getTenantId(), value.getOwnerType(), value.getOwnerId(), value.getFieldCode());
        if (existing == null) {
            return save(value);
        }
        LambdaUpdateWrapper<ProtectedFieldValue> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(ProtectedFieldValue::getTenantId, value.getTenantId())
                .eq(ProtectedFieldValue::getOwnerType, value.getOwnerType()).eq(ProtectedFieldValue::getFieldCode, value.getFieldCode())
                .eq(ProtectedFieldValue::getOwnerId, value.getOwnerId()).eq(ProtectedFieldValue::getVersion, existing.getVersion())
                .set(ProtectedFieldValue::getProviderId, value.getProviderId())
                .set(ProtectedFieldValue::getProviderVersion, value.getProviderVersion())
                .set(ProtectedFieldValue::getKeyVersion, value.getKeyVersion())
                .set(ProtectedFieldValue::getProfileVersion, value.getProfileVersion())
                .set(ProtectedFieldValue::getEqIdx, value.getEqIdx()).set(ProtectedFieldValue::getMaskedValue, value.getMaskedValue())
                .set(ProtectedFieldValue::getVersion, existing.getVersion() + 1);
        return update(updateWrapper);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void delete(String tenantId, String ownerType, Long ownerId, java.util.Set<String> fieldCodes) {
        if (CollectionUtils.isEmpty(fieldCodes)) {
            return;
        }
        remove(new LambdaQueryWrapper<ProtectedFieldValue>().eq(ProtectedFieldValue::getTenantId, tenantId)
                .eq(ProtectedFieldValue::getOwnerType, ownerType).eq(ProtectedFieldValue::getOwnerId, ownerId)
                .in(ProtectedFieldValue::getFieldCode, fieldCodes));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deleteAll(String tenantId, String ownerType, Long ownerId) {
        remove(new LambdaQueryWrapper<ProtectedFieldValue>().eq(ProtectedFieldValue::getTenantId, tenantId)
                .eq(ProtectedFieldValue::getOwnerType, ownerType).eq(ProtectedFieldValue::getOwnerId, ownerId));
    }
}
