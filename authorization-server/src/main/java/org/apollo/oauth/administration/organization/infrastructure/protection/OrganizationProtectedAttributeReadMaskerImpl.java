package org.apollo.oauth.administration.organization.infrastructure.protection;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.organization.domain.model.OrganizationProtectedAttributeConsistencyException;
import org.apollo.oauth.administration.organization.domain.service.OrganizationProtectedAttributeReadMasker;
import org.apollo.oauth.administration.organization.infrastructure.entity.OrganizationAttribute;
import org.apollo.oauth.administration.protection.domain.model.DynamicProtectedAttributeCatalog;
import org.apollo.oauth.administration.protection.domain.model.DynamicProtectedAttributeMapping;
import org.apollo.oauth.administration.protection.domain.model.ProtectionOwnerType;
import org.apollo.oauth.protection.projection.domain.repository.ProtectedFieldValueRepository;
import org.apollo.oauth.protection.projection.infrastructure.entity.ProtectedFieldValue;
import org.apollo.protection.sdk.context.TenantResolver;
import org.springframework.stereotype.Component;

/**
 * 组织动态属性读取掩码适配器。
 *
 * <p>该类只查询 ORGANIZATION 投影中的 masked_value 并替换业务密文列，不调用解密接口。
 * 空值允许没有投影；非空密文没有投影、投影缺少掩码或完整读取出现孤儿投影时均抛出不含敏感值的一致性异常。</p>
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
@Component
public class OrganizationProtectedAttributeReadMaskerImpl implements OrganizationProtectedAttributeReadMasker {

    private final DynamicProtectedAttributeCatalog catalog;
    private final ProtectedFieldValueRepository protectedFieldValueRepository;
    private final TenantResolver tenantResolver;

    /**
     * OrganizationProtectedAttributeReadMaskerImpl构造器。
     *
     * @param catalog                       catalog参数
     * @param protectedFieldValueRepository 保护字段值Repository参数
     * @param tenantResolver                租户解析器参数
     */
    public OrganizationProtectedAttributeReadMaskerImpl(DynamicProtectedAttributeCatalog catalog,
                                                        ProtectedFieldValueRepository protectedFieldValueRepository,
                                                        TenantResolver tenantResolver) {
        this.catalog = catalog;
        this.protectedFieldValueRepository = protectedFieldValueRepository;
        this.tenantResolver = tenantResolver;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<OrganizationAttribute> mask(List<OrganizationAttribute> attributes) {
        return mask(attributes, false);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<OrganizationAttribute> maskComplete(List<OrganizationAttribute> attributes) {
        return mask(attributes, true);
    }

    private List<OrganizationAttribute> mask(List<OrganizationAttribute> attributes, boolean complete) {
        if (CollectionUtils.isEmpty(attributes)) {
            return Collections.emptyList();
        }
        boolean hasProtectedAttribute = false;
        for (OrganizationAttribute attribute : attributes) {
            if (catalog.findByPhysicalCode(ProtectionOwnerType.ORGANIZATION.getCode(),
                    attribute.getFieldCode()) != null) {
                hasProtectedAttribute = true;
                break;
            }
        }
        if (!hasProtectedAttribute) {
            return attributes;
        }
        String tenantId = requiredTenantId();
        List<Long> ownerIds = attributes.stream()
                .map(OrganizationAttribute::getOrganizationId).filter(id -> id != null).distinct()
                .collect(Collectors.toList());
        Map<String, ProtectedFieldValue> projections = projectionIndex(tenantId, ownerIds);
        List<OrganizationAttribute> result = new ArrayList<>(attributes.size());
        Set<String> matchedProjections = new HashSet<>();
        for (OrganizationAttribute attribute : attributes) {
            DynamicProtectedAttributeMapping mapping = catalog.findByPhysicalCode(
                    ProtectionOwnerType.ORGANIZATION.getCode(), attribute.getFieldCode());
            if (mapping == null) {
                result.add(attribute);
                continue;
            }
            String key = projectionKey(attribute.getOrganizationId(), mapping.getFieldCode());
            ProtectedFieldValue projection = projections.get(key);
            if (StringUtils.isBlank(attribute.getFieldValue())) {
                if (projection != null) {
                    throw new OrganizationProtectedAttributeConsistencyException(
                            "organization protected attribute is blank but its projection exists");
                }
                result.add(attribute);
                continue;
            }
            if (projection == null || StringUtils.isBlank(projection.getMaskedValue())
                    || StringUtils.isBlank(projection.getEqIdx())) {
                throw new OrganizationProtectedAttributeConsistencyException(
                        "organization protected attribute projection is missing or incomplete");
            }
            matchedProjections.add(key);
            OrganizationAttribute masked = copy(attribute);
            masked.setFieldValue(projection.getMaskedValue());
            result.add(masked);
        }
        if (complete && !matchedProjections.equals(projections.keySet())) {
            throw new OrganizationProtectedAttributeConsistencyException(
                    "organization protected attribute projection has no business attribute row");
        }
        return result;
    }

    private Map<String, ProtectedFieldValue> projectionIndex(String tenantId, List<Long> ownerIds) {
        if (CollectionUtils.isEmpty(ownerIds)) {
            return Collections.emptyMap();
        }
        Collection<ProtectedFieldValue> values = protectedFieldValueRepository.list(tenantId,
                ProtectionOwnerType.ORGANIZATION.getCode(), ownerIds);
        Map<String, ProtectedFieldValue> result = new HashMap<>();
        for (ProtectedFieldValue value : values) {
            String key = projectionKey(value.getOwnerId(), value.getFieldCode());
            if (result.put(key, value) != null) {
                throw new OrganizationProtectedAttributeConsistencyException(
                        "organization protected attribute projection is duplicated");
            }
        }
        return result;
    }

    private OrganizationAttribute copy(OrganizationAttribute source) {
        OrganizationAttribute target = new OrganizationAttribute();
        target.setId(source.getId());
        target.setOrganizationId(source.getOrganizationId());
        target.setFieldType(source.getFieldType());
        target.setFieldCode(source.getFieldCode());
        target.setFieldName(source.getFieldName());
        target.setFieldValue(source.getFieldValue());
        target.setCreatedAt(source.getCreatedAt());
        target.setCreatedBy(source.getCreatedBy());
        target.setUpdatedAt(source.getUpdatedAt());
        target.setUpdatedBy(source.getUpdatedBy());
        target.setTenantId(source.getTenantId());
        return target;
    }

    private String requiredTenantId() {
        String tenantId = tenantResolver == null ? null : tenantResolver.getTenantId();
        if (StringUtils.isBlank(tenantId)) {
            throw new OrganizationProtectedAttributeConsistencyException(
                    "organization protected attribute read requires a tenant context");
        }
        return tenantId;
    }

    private String projectionKey(Long ownerId, String fieldCode) {
        return ownerId + ":" + fieldCode;
    }
}
