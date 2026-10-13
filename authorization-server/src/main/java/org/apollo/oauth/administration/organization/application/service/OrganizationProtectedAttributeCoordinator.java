package org.apollo.oauth.administration.organization.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.organization.application.model.OrganizationProtectedAttributeWriteResult;
import org.apollo.oauth.administration.organization.domain.model.OrganizationProtectedAttributeConsistencyException;
import org.apollo.oauth.administration.organization.domain.repository.OrganizationAttributeRepository;
import org.apollo.oauth.administration.organization.infrastructure.entity.OrganizationAttribute;
import org.apollo.oauth.administration.protection.domain.model.DynamicProtectedAttributeCatalog;
import org.apollo.oauth.administration.protection.domain.model.DynamicProtectedAttributeMapping;
import org.apollo.oauth.administration.protection.domain.model.ProtectionOwnerType;
import org.apollo.oauth.protection.projection.domain.repository.ProtectedFieldValueRepository;
import org.apollo.oauth.protection.projection.infrastructure.entity.ProtectedFieldValue;
import org.apollo.oauth.administration.shared.domain.model.attribute.ExtendedAttribute;
import org.apollo.oauth.administration.shared.domain.model.attribute.ExtendedAttributeField;
import org.apollo.protection.sdk.context.TenantResolver;
import org.apollo.protection.sdk.operation.PreparedProtection;
import org.apollo.protection.sdk.operation.ProtectionWritePreparer;
import org.apollo.protection.sdk.projection.ProtectedFieldValueStore;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 组织动态属性写入与删除协调器。
 *
 * <p>调用方必须已经或即将在同一个本地事务中写业务属性行；本类在该事务内先写投影再返回待落库密文。
 * 缺失/null/空字符串表示不更新，掩码原样回传保留原密文，新的非空值重新保护。任何目录、投影或保护服务
 * 不一致均抛出不含敏感值的异常并回滚，不允许明文 fallback。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Service
public class OrganizationProtectedAttributeCoordinator {

    private static final String ADP_ENVELOPE_PREFIX = "adp:v1:";

    private final OrganizationAttributeRepository organizationAttributeRepository;
    private final ProtectedFieldValueRepository protectedFieldValueRepository;
    private final ProtectedFieldValueStore protectedFieldValueStore;
    private final ProtectionWritePreparer protectionWritePreparer;
    private final DynamicProtectedAttributeCatalog catalog;
    private final TenantResolver tenantResolver;

    /**
     * OrganizationProtectedAttributeCoordinator构造器。
     *
     * @param organizationAttributeRepository 组织属性Repository参数
     * @param protectedFieldValueRepository   保护字段值Repository参数
     * @param protectedFieldValueStore        保护字段值Store参数
     * @param protectionWritePreparer         protection写入Preparer参数
     * @param catalog                         catalog参数
     * @param tenantResolver                  租户解析器参数
     */
    public OrganizationProtectedAttributeCoordinator(OrganizationAttributeRepository organizationAttributeRepository,
                                                     ProtectedFieldValueRepository protectedFieldValueRepository,
                                                     ProtectedFieldValueStore protectedFieldValueStore,
                                                     ProtectionWritePreparer protectionWritePreparer,
                                                     DynamicProtectedAttributeCatalog catalog,
                                                     TenantResolver tenantResolver) {
        this.organizationAttributeRepository = organizationAttributeRepository;
        this.protectedFieldValueRepository = protectedFieldValueRepository;
        this.protectedFieldValueStore = protectedFieldValueStore;
        this.protectionWritePreparer = protectionWritePreparer;
        this.catalog = catalog;
        this.tenantResolver = tenantResolver;
    }

    /**
     * 协调批量保存，返回只包含需要落库的普通/受保护字段；投影 ownerId 固定为 organizationId。
     *
     * @param input input参数
     * @return 处理结果
     */
    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public OrganizationProtectedAttributeWriteResult save(ExtendedAttribute input) {
        if (input == null || input.getOwnerId() == null || CollectionUtils.isEmpty(input.getFieldList())) {
            return new OrganizationProtectedAttributeWriteResult(0, 0, 0);
        }
        String tenantId = requiredTenantId();
        Map<String, OrganizationAttribute> existing = existingAttributes(input.getOwnerId());
        Map<String, ProtectedFieldValue> projections = projectionIndex(tenantId, input.getOwnerId());
        validateExisting(existing, projections);

        List<ExtendedAttributeField> output = new ArrayList<>();
        int updated = 0;
        int preserved = 0;
        int absent = 0;
        for (ExtendedAttributeField field : input.getFieldList()) {
            DynamicProtectedAttributeMapping mapping = mapping(field == null ? null : field.getFieldCode());
            if (mapping == null) {
                output.add(field);
                continue;
            }
            boolean requestPresent = field.getRequestPresent() != null && field.getRequestPresent();
            OrganizationAttribute current = existing.get(mapping.getPhysicalFieldCode());
            if (!requestPresent && current != null) {
                absent++;
                continue;
            }
            if (StringUtils.isBlank(field.getFieldValue())) {
                if (current == null) {
                    ExtendedAttributeField blank = copy(field, null);
                    blank.setRequestPresent(Boolean.TRUE);
                    blank.setDefaultValueApplied(Boolean.FALSE);
                    output.add(blank);
                    absent++;
                } else {
                    absent++;
                }
                continue;
            }
            if (StringUtils.startsWith(field.getFieldValue(), ADP_ENVELOPE_PREFIX)) {
                throw new OrganizationProtectedAttributeConsistencyException(
                        "organization protected attribute input must not be a ciphertext envelope");
            }
            ProtectedFieldValue projection = projections.get(mapping.getFieldCode());
            if (current != null && projection != null
                    && StringUtils.equals(field.getFieldValue(), projection.getMaskedValue())) {
                preserved++;
                continue;
            }
            PreparedProtection prepared = protectionWritePreparer.prepare(String.valueOf(input.getOwnerId()),
                    mapping.getDescriptor(), field.getFieldValue());
            protectedFieldValueStore.replace(tenantId, mapping.getOwnerType(), input.getOwnerId(), prepared);
            output.add(copy(field, prepared.getCiphertext()));
            updated++;
        }
        organizationAttributeRepository.saveAttributeBatch(new ExtendedAttribute()
                .setOwnerId(input.getOwnerId()).setFieldList(output));
        return new OrganizationProtectedAttributeWriteResult(updated, preserved, absent);
    }

    /**
     * 直接新增入口：返回待保存实体；新空值按普通空值保存，非空受保护值保存密文。
     *
     * @param input input参数
     * @return 处理结果
     */
    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public OrganizationAttribute prepareSave(OrganizationAttribute input) {
        if (input == null) {
            return null;
        }
        DynamicProtectedAttributeMapping mapping = mapping(input.getFieldCode());
        if (mapping == null) {
            return input;
        }
        String tenantId = requiredTenantId();
        Long ownerId = requiredOwnerId(input);
        OrganizationAttribute current = organizationAttributeRepository.getOne(
                new LambdaQueryWrapper<OrganizationAttribute>()
                        .eq(OrganizationAttribute::getOrganizationId, ownerId)
                        .eq(OrganizationAttribute::getFieldCode, mapping.getPhysicalFieldCode()));
        if (current != null) {
            throw new OrganizationProtectedAttributeConsistencyException(
                    "organization protected attribute already exists; use update");
        }
        ProtectedFieldValue projection = protectedFieldValueRepository.get(tenantId, mapping.getOwnerType(),
                ownerId, mapping.getFieldCode());
        if (projection != null) {
            throw new OrganizationProtectedAttributeConsistencyException(
                    "organization protected attribute projection has no business attribute row");
        }
        if (StringUtils.isBlank(input.getFieldValue())) {
            return input;
        }
        rejectUnsafeInput(input.getFieldValue());
        PreparedProtection prepared = protectionWritePreparer.prepare(String.valueOf(ownerId),
                mapping.getDescriptor(), input.getFieldValue());
        protectedFieldValueStore.replace(tenantId, mapping.getOwnerType(), requiredOwnerId(input), prepared);
        input.setFieldValue(prepared.getCiphertext());
        return input;
    }

    /**
     * 直接更新入口：受保护空值不更新密文，掩码回传不更新投影，不同非空值重新保护。
     *
     * @param input input参数
     * @return 处理结果
     */
    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public DirectUpdate prepareUpdate(OrganizationAttribute input) {
        if (input == null || input.getId() == null) {
            return new DirectUpdate(input, true, false, null);
        }
        OrganizationAttribute current = organizationAttributeRepository.getById(input.getId());
        if (current == null) {
            return new DirectUpdate(input, true, false, null);
        }
        if (input.getFieldCode() != null && !StringUtils.equals(input.getFieldCode(), current.getFieldCode())
                && isProtected(input.getFieldCode())) {
            throw new OrganizationProtectedAttributeConsistencyException(
                    "organization attribute cannot be changed into a protected attribute");
        }
        DynamicProtectedAttributeMapping mapping = mapping(current.getFieldCode());
        if (mapping == null) {
            return new DirectUpdate(input, true, false, null);
        }
        if (input.getOrganizationId() != null && !input.getOrganizationId().equals(current.getOrganizationId())) {
            throw new OrganizationProtectedAttributeConsistencyException(
                    "organization protected attribute owner cannot be changed");
        }
        input.setOrganizationId(current.getOrganizationId());
        input.setFieldCode(current.getFieldCode());
        String tenantId = requiredTenantId();
        ProtectedFieldValue projection = protectedFieldValueRepository.get(tenantId, mapping.getOwnerType(),
                current.getOrganizationId(), mapping.getFieldCode());
        if (StringUtils.isBlank(current.getFieldValue())) {
            return new DirectUpdate(input, false, true, current.getFieldValue());
        }
        if (!StringUtils.startsWith(current.getFieldValue(), ADP_ENVELOPE_PREFIX)) {
            throw new OrganizationProtectedAttributeConsistencyException(
                    "organization protected attribute business value is not a protected envelope");
        }
        if (projection == null || StringUtils.isBlank(projection.getMaskedValue())
                || StringUtils.isBlank(projection.getEqIdx())) {
            throw new OrganizationProtectedAttributeConsistencyException(
                    "organization protected attribute projection is missing or incomplete");
        }
        rejectEnvelope(input.getFieldValue());
        if (projection != null && StringUtils.equals(input.getFieldValue(), projection.getMaskedValue())) {
            return new DirectUpdate(input, false, true, current.getFieldValue());
        }
        PreparedProtection prepared = protectionWritePreparer.prepare(String.valueOf(current.getOrganizationId()),
                mapping.getDescriptor(),
                input.getFieldValue());
        protectedFieldValueStore.replace(tenantId, mapping.getOwnerType(), current.getOrganizationId(), prepared);
        input.setFieldValue(prepared.getCiphertext());
        return new DirectUpdate(input, true, true, current.getFieldValue());
    }

    /**
     * 删除单个属性行并仅清理该物理字段对应的投影，调用方事务内执行。
     *
     * @param attributeId 属性ID
     * @return 是否成功
     */
    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public boolean deleteAttribute(Long attributeId) {
        if (attributeId == null) {
            return false;
        }
        OrganizationAttribute attribute = organizationAttributeRepository.getById(attributeId);
        if (attribute == null) {
            return false;
        }
        DynamicProtectedAttributeMapping mapping = mapping(attribute.getFieldCode());
        boolean removed = organizationAttributeRepository.removeById(attributeId);
        if (removed && mapping != null) {
            protectedFieldValueStore.delete(requiredTenantId(), mapping.getOwnerType(),
                    attribute.getOrganizationId(), Collections.singleton(mapping.getFieldCode()));
        }
        return removed;
    }

    /**
     * 删除组织全部属性时同事务清理全部 ORGANIZATION 投影。
     *
     * @param ownerId 所有者ID
     */
    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public void deleteByOwnerId(Long ownerId) {
        if (ownerId == null) {
            return;
        }
        organizationAttributeRepository.deleteAttributeByOwnerId(ownerId);
        protectedFieldValueStore.delete(requiredTenantId(), ProtectionOwnerType.ORGANIZATION.getCode(),
                ownerId, null);
    }

    /**
     * 物理删除组织全部属性时同事务清理全部 ORGANIZATION 投影，保持删除语义不变。
     *
     * @param ownerId 所有者ID
     */
    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public void deletePhysicalByOwnerId(Long ownerId) {
        if (ownerId == null) {
            return;
        }
        organizationAttributeRepository.deletePhysicalAttributeByOwnerId(ownerId);
        protectedFieldValueStore.delete(requiredTenantId(), ProtectionOwnerType.ORGANIZATION.getCode(),
                ownerId, null);
    }

    /**
     * 批量删除组织属性时逐组织清理全部投影，保持业务行与投影同事务。
     *
     * @param ownerIds 所有者ID集合
     */
    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public void deleteByOwnerIds(List<Long> ownerIds) {
        if (CollectionUtils.isEmpty(ownerIds)) {
            return;
        }
        organizationAttributeRepository.deleteAttributeByOwnerIds(ownerIds);
        String tenantId = requiredTenantId();
        for (Long ownerId : ownerIds) {
            protectedFieldValueStore.delete(tenantId, ProtectionOwnerType.ORGANIZATION.getCode(), ownerId, null);
        }
    }

    /**
     * 判断业务 EAV 物理字段编码是否属于 ORGANIZATION 动态保护目录；未登记字段由普通属性路径处理。
     *
     * @param physicalFieldCode 物理字段编码参数
     * @return 是否成功
     */
    public boolean isProtected(String physicalFieldCode) {
        return mapping(physicalFieldCode) != null;
    }

    private void validateExisting(Map<String, OrganizationAttribute> existing,
                                  Map<String, ProtectedFieldValue> projections) {
        Set<String> mappedProjectionCodes = new HashSet<>();
        for (DynamicProtectedAttributeMapping mapping : catalog.listByOwnerType(
                ProtectionOwnerType.ORGANIZATION.getCode())) {
            mappedProjectionCodes.add(mapping.getFieldCode());
            OrganizationAttribute attribute = existing.get(mapping.getPhysicalFieldCode());
            ProtectedFieldValue projection = projections.get(mapping.getFieldCode());
            if (attribute == null) {
                if (projection != null) {
                    throw new OrganizationProtectedAttributeConsistencyException(
                            "organization protected attribute projection has no business attribute row");
                }
                continue;
            }
            if (StringUtils.isBlank(attribute.getFieldValue())) {
                if (projection != null) {
                    throw new OrganizationProtectedAttributeConsistencyException(
                            "organization protected attribute is blank but its projection exists");
                }
                continue;
            }
            if (!StringUtils.startsWith(attribute.getFieldValue(), ADP_ENVELOPE_PREFIX)) {
                throw new OrganizationProtectedAttributeConsistencyException(
                        "organization protected attribute business value is not a protected envelope");
            }
            if (projection == null || StringUtils.isBlank(projection.getMaskedValue())
                    || StringUtils.isBlank(projection.getEqIdx())) {
                throw new OrganizationProtectedAttributeConsistencyException(
                        "organization protected attribute projection is missing or incomplete");
            }
        }
    }

    private Map<String, OrganizationAttribute> existingAttributes(Long ownerId) {
        List<OrganizationAttribute> values = organizationAttributeRepository.list(
                new LambdaQueryWrapper<OrganizationAttribute>().eq(OrganizationAttribute::getOrganizationId, ownerId));
        Map<String, OrganizationAttribute> result = new HashMap<>();
        for (OrganizationAttribute value : values) {
            if (result.put(value.getFieldCode(), value) != null) {
                throw new OrganizationProtectedAttributeConsistencyException(
                        "organization protected attribute row is duplicated");
            }
        }
        return result;
    }

    private Map<String, ProtectedFieldValue> projectionIndex(String tenantId, Long ownerId) {
        List<ProtectedFieldValue> values = protectedFieldValueRepository.list(tenantId,
                ProtectionOwnerType.ORGANIZATION.getCode(), Collections.singletonList(ownerId));
        Map<String, ProtectedFieldValue> result = new HashMap<>();
        for (ProtectedFieldValue value : values) {
            if (result.put(value.getFieldCode(), value) != null) {
                throw new OrganizationProtectedAttributeConsistencyException(
                        "organization protected attribute projection is duplicated");
            }
        }
        return result;
    }

    private DynamicProtectedAttributeMapping mapping(String physicalFieldCode) {
        return catalog.findByPhysicalCode(ProtectionOwnerType.ORGANIZATION.getCode(), physicalFieldCode);
    }

    private void rejectEnvelope(String value) {
        if (StringUtils.startsWith(value, ADP_ENVELOPE_PREFIX)) {
            throw new OrganizationProtectedAttributeConsistencyException(
                    "organization protected attribute input must not be a ciphertext envelope");
        }
    }

    /**
     * 新值没有可匹配的已存掩码时不得接受掩码样式输入，防止把掩码重新保护成新的业务密文。
     */
    private void rejectUnsafeInput(String value) {
        rejectEnvelope(value);
        if (StringUtils.contains(value, '*')) {
            throw new OrganizationProtectedAttributeConsistencyException(
                    "organization protected attribute input must not be an unmatched masked value");
        }
    }

    private Long requiredOwnerId(OrganizationAttribute attribute) {
        if (attribute.getOrganizationId() == null) {
            throw new OrganizationProtectedAttributeConsistencyException(
                    "organization protected attribute owner is required");
        }
        return attribute.getOrganizationId();
    }

    private String requiredTenantId() {
        String tenantId = tenantResolver == null ? null : tenantResolver.getTenantId();
        if (StringUtils.isBlank(tenantId)) {
            throw new OrganizationProtectedAttributeConsistencyException(
                    "organization protected attribute operation requires a tenant context");
        }
        return tenantId;
    }

    private ExtendedAttributeField copy(ExtendedAttributeField source, String value) {
        return new ExtendedAttributeField().setFieldType(source.getFieldType())
                .setFieldCode(source.getFieldCode()).setFieldName(source.getFieldName()).setFieldValue(value)
                .setRequestPresent(source.getRequestPresent()).setDefaultValueApplied(source.getDefaultValueApplied());
    }

    /**
     * 直接更新结果；updateFieldValue=false 表示保留原密文且本次不得更新 field_value。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    public static final class DirectUpdate {
        private final OrganizationAttribute attribute;
        private final boolean updateFieldValue;
        private final boolean protectedUpdate;
        private final String expectedFieldValue;

        private DirectUpdate(OrganizationAttribute attribute, boolean updateFieldValue, boolean protectedUpdate,
                             String expectedFieldValue) {
            this.attribute = attribute;
            this.updateFieldValue = updateFieldValue;
            this.protectedUpdate = protectedUpdate;
            this.expectedFieldValue = expectedFieldValue;
        }

        /**
         * 获取属性。
         *
         * @return 处理结果
         */
        public OrganizationAttribute getAttribute() {
            return attribute;
        }

        /**
         * 判断更新字段值。
         *
         * @return 是否成功
         */
        public boolean isUpdateFieldValue() {
            return updateFieldValue;
        }

        /**
         * 判断保护更新。
         *
         * @return 是否成功
         */
        public boolean isProtectedUpdate() {
            return protectedUpdate;
        }

        /**
         * 获取Expected字段值。
         *
         * @return 字符串结果
         */
        public String getExpectedFieldValue() {
            return expectedFieldValue;
        }
    }
}
