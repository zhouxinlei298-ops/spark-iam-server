package com.github.sparkzxl.oauth.protection.infrastructure.adapter;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import com.github.sparkzxl.oauth.protection.domain.repository.ProtectedFieldValueRepository;
import com.github.sparkzxl.oauth.protection.infrastructure.entity.ProtectedFieldValue;
import com.github.sparkzxl.protection.sdk.operation.PreparedProtection;
import com.github.sparkzxl.protection.sdk.projection.ProtectedFieldProjection;
import com.github.sparkzxl.protection.sdk.projection.ProtectedFieldValueStore;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 用户中心受保护字段投影存储适配器
 * </p>
 *
 * <p>该适配器将 SDK SPI 映射到 sys_protected_field_value，fieldCode 始终是保护字段编码而非属性物理编码。
 * 只读取掩码、索引和版本投影，不传递明文或业务密文；replace/delete 必须由调用方已有本地事务包裹，失败会抛错回滚。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-12 00:00:00
 */
@Component
public class ProtectedFieldValueStoreAdapter implements ProtectedFieldValueStore {

    private final ProtectedFieldValueRepository protectedFieldValueRepository;

    /**
     * ProtectedFieldValueStoreAdapter构造器。
     *
     * @param protectedFieldValueRepository 保护字段值Repository参数
     */
    public ProtectedFieldValueStoreAdapter(ProtectedFieldValueRepository protectedFieldValueRepository) {
        this.protectedFieldValueRepository = protectedFieldValueRepository;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ProtectedFieldProjection> find(String tenantId, String ownerType, Long ownerId) {
        return protectedFieldValueRepository.list(tenantId, ownerType, java.util.Collections.singletonList(ownerId))
                .stream().map(this::projection).collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ProtectedFieldProjection> find(String tenantId, String ownerType, Collection<Long> ownerIds) {
        return protectedFieldValueRepository.list(tenantId, ownerType, ownerIds).stream()
                .map(this::projection).collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void replace(String tenantId, String ownerType, Long ownerId, PreparedProtection prepared) {
        ProtectedFieldValue value = new ProtectedFieldValue().setTenantId(tenantId).setOwnerType(ownerType)
                .setOwnerId(ownerId).setFieldCode(prepared.getDescriptor().getFieldCode())
                .setProviderId(prepared.getProviderId()).setProviderVersion(prepared.getProviderVersion())
                .setKeyVersion(prepared.getKeyVersion()).setIndexKeyVersion(prepared.getIndexKeyVersion())
                .setProfileVersion(prepared.getProfileVersion())
                .setEqIdx(prepared.getExactIndex()).setMaskedValue(prepared.getMaskedValue());
        if (!protectedFieldValueRepository.replace(value)) {
            throw new com.github.sparkzxl.protection.sdk.exception.ProtectedWriteException("protected field projection was rejected");
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void delete(String tenantId, String ownerType, Long ownerId, Set<String> fieldCodes) {
        // null 表示按 owner 删除全部投影；空集合是明确 no-op，不能误删任何投影。
        if (fieldCodes == null) {
            protectedFieldValueRepository.deleteAll(tenantId, ownerType, ownerId);
        } else {
            protectedFieldValueRepository.delete(tenantId, ownerType, ownerId, fieldCodes);
        }
    }

    private ProtectedFieldProjection projection(ProtectedFieldValue value) {
        return new ProtectedFieldProjection(value.getOwnerId(), value.getFieldCode(), value.getMaskedValue(), value.getEqIdx(),
                value.getProviderId(), value.getProviderVersion(), value.getKeyVersion(),
                value.getIndexKeyVersion(), value.getProfileVersion());
    }
}
