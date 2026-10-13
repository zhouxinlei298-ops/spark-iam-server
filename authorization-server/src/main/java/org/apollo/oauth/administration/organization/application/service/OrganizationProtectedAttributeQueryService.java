package org.apollo.oauth.administration.organization.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.organization.domain.model.OrganizationProtectedAttributeConsistencyException;
import org.apollo.oauth.administration.organization.domain.repository.OrganizationAttributeRepository;
import org.apollo.oauth.administration.organization.infrastructure.entity.OrganizationAttribute;
import org.apollo.oauth.administration.protection.domain.model.DynamicProtectedAttributeCatalog;
import org.apollo.oauth.administration.protection.domain.model.DynamicProtectedAttributeMapping;
import org.apollo.oauth.administration.protection.domain.model.ProtectionOwnerType;
import org.apollo.oauth.protection.projection.domain.repository.ProtectedFieldValueRepository;
import org.apollo.oauth.protection.projection.infrastructure.entity.ProtectedFieldValue;
import org.apollo.oauth.administration.shared.domain.model.common.AttributeCondition;
import org.apollo.oauth.administration.shared.domain.model.common.ConditionTypeEnum;
import org.apollo.oauth.administration.shared.infrastructure.query.ExtendedAttributeQueryConditionBuilder;
import org.apollo.protection.sdk.context.TenantResolver;
import org.apollo.protection.sdk.operation.ProtectionSearchTokenPreparer;
import org.springframework.stereotype.Service;

/**
 * 组织扩展属性查询边界。
 *
 * <p>受保护动态属性只允许 EQ，并使用 SDK 生成的精确索引查询投影表；LIKE、NEQ、范围和 JSON
 * 查询在构造 SQL 前拒绝，绝不把明文或密文写入 field_value 条件。普通属性仍走原 EAV 查询。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Service
public class OrganizationProtectedAttributeQueryService {

    private final OrganizationAttributeRepository organizationAttributeRepository;
    private final ProtectedFieldValueRepository protectedFieldValueRepository;
    private final ProtectionSearchTokenPreparer protectionSearchTokenPreparer;
    private final DynamicProtectedAttributeCatalog catalog;
    private final TenantResolver tenantResolver;

    /**
     * OrganizationProtectedAttributeQueryService构造器。
     *
     * @param organizationAttributeRepository 组织属性Repository参数
     * @param protectedFieldValueRepository   保护字段值Repository参数
     * @param protectionSearchTokenPreparer   protectionSearch令牌Preparer参数
     * @param catalog                         catalog参数
     * @param tenantResolver                  租户解析器参数
     */
    public OrganizationProtectedAttributeQueryService(OrganizationAttributeRepository organizationAttributeRepository,
                                                      ProtectedFieldValueRepository protectedFieldValueRepository,
                                                      ProtectionSearchTokenPreparer protectionSearchTokenPreparer,
                                                      DynamicProtectedAttributeCatalog catalog,
                                                      TenantResolver tenantResolver) {
        this.organizationAttributeRepository = organizationAttributeRepository;
        this.protectedFieldValueRepository = protectedFieldValueRepository;
        this.protectionSearchTokenPreparer = protectionSearchTokenPreparer;
        this.catalog = catalog;
        this.tenantResolver = tenantResolver;
    }

    /**
     * 按扩展属性条件求组织 ID 交集。
     *
     * <p>受保护动态字段仅接受 EQ，并先由 SDK 生成精确索引后查询投影；普通字段仍按原 EAV 条件查询。
     * 本方法不开事务，调用方如需与其他数据保持一致，应使用已读取的 ID 集合自行收敛事务边界。</p>
     *
     * @param conditions 条件参数
     * @return 结果列表，无匹配记录时为空
     */
    public List<Long> findOwnerIds(List<AttributeCondition> conditions) {
        ExtendedAttributeQueryConditionBuilder.validate(conditions);
        if (conditions == null || conditions.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Long> matched = null;
        for (AttributeCondition condition : conditions) {
            Set<Long> current = findConditionOwnerIds(condition);
            if (current.isEmpty()) {
                return Collections.emptyList();
            }
            if (matched == null) {
                matched = new LinkedHashSet<>(current);
            } else {
                matched.retainAll(current);
                if (matched.isEmpty()) {
                    return Collections.emptyList();
                }
            }
        }
        return matched == null ? Collections.emptyList() : new ArrayList<>(matched);
    }

    private Set<Long> findConditionOwnerIds(AttributeCondition condition) {
        DynamicProtectedAttributeMapping mapping = catalog.findByPhysicalCode(
                ProtectionOwnerType.ORGANIZATION.getCode(), condition.getFieldCode());
        if (mapping == null) {
            List<OrganizationAttribute> values = organizationAttributeRepository.list(
                    ExtendedAttributeQueryConditionBuilder.append(new QueryWrapper<OrganizationAttribute>(), condition));
            return values.stream().map(OrganizationAttribute::getOrganizationId)
                    .filter(Objects::nonNull).collect(Collectors.toCollection(LinkedHashSet::new));
        }
        ConditionTypeEnum type = ConditionTypeEnum.convert(condition.getCondition());
        if (type != ConditionTypeEnum.EQ) {
            throw new IllegalArgumentException(
                    "Protected organization attribute only supports EQ query, condition ["
                            + type.name() + "] is rejected");
        }
        String tenantId = tenantResolver == null ? null : tenantResolver.getTenantId();
        if (StringUtils.isBlank(tenantId)) {
            throw new OrganizationProtectedAttributeConsistencyException(
                    "organization protected attribute query requires a tenant context");
        }
        String exactIndex = protectionSearchTokenPreparer.prepareExactToken(mapping.getDescriptor(),
                condition.getActualValue());
        return protectedFieldValueRepository.listByEqIdx(tenantId, mapping.getOwnerType(),
                        mapping.getFieldCode(), exactIndex).stream()
                .map(ProtectedFieldValue::getOwnerId).filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }
}
