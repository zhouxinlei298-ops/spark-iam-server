package com.github.sparkzxl.oauth.administration.principal.application.service.query;

import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.List;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.principal.domain.query.RbacEnterpriseCriteria;
import com.github.sparkzxl.oauth.administration.principal.domain.query.RbacOrganizationCriteria;
import com.github.sparkzxl.oauth.administration.principal.domain.query.RbacOrganizationRoleCriteria;
import com.github.sparkzxl.oauth.administration.principal.domain.query.RbacOrganizationRoleStationCriteria;
import com.github.sparkzxl.oauth.administration.principal.domain.query.Rbac0Criteria;
import com.github.sparkzxl.oauth.administration.principal.domain.query.Rbac1Criteria;
import com.github.sparkzxl.oauth.administration.principal.domain.query.Rbac2Criteria;
import com.github.sparkzxl.oauth.administration.principal.domain.query.RbacDataCriteria;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.RBACModelEnum;
import org.springframework.stereotype.Component;

/**
 * RBAC 分页查询校验器。
 *
 * <p>负责校验权限模型分支唯一、必填条件组合、集合上限和模糊查询安全边界；
 * 只校验查询契约，不决定调用者是否拥有数据权限。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see RbacDataCriteria
 */
@Component
public class RBACDataQueryValidator {

    private static final int MAX_ITEMS = 50;
    private static final int MAX_NAME_LENGTH = 50;

    /**
     * 校验集合条件不超过分页查询上限。
     *
     * @param values 待校验集合，允许为空
     */
    public void validateListSize(List<?> values) {
        ArgumentAssert.isTrue(values == null || values.size() <= MAX_ITEMS,
                "查询列表最多支持50项");
    }

    private void validateName(String value) {
        ArgumentAssert.isTrue(value == null || (value.length() <= MAX_NAME_LENGTH
                        && !value.contains("%") && !value.contains("_") && !value.contains("\\")),
                "模糊查询名称最多50字符，且不能包含%、_或反斜杠");
    }

    /**
     * 校验 RBAC 查询条件。
     *
     * @param query RBAC 查询条件；为空表示不启用 RBAC 过滤
     */
    public void validate(RbacDataCriteria query) {
        if (query == null) {
            return;
        }
        // 1. 只有实际包含筛选字段的分支才算激活；反序列化产生的空对象不视为冲突。
        RBACModelEnum model = RBACModelEnum.getByCode(query.getRbacModel());
        ArgumentAssert.notNull(model, "RBAC权限模型不支持");
        boolean rbac0Active = hasRbac0Criteria(query.getRbac0());
        boolean rbac1Active = hasRbac1Criteria(query.getRbac1());
        boolean rbac2Active = hasRbac2Criteria(query.getRbac2());
        ArgumentAssert.isFalse(rbac0Active && rbac1Active,
                "RBAC查询条件同时包含rbac0和rbac1");
        ArgumentAssert.isFalse(rbac0Active && rbac2Active,
                "RBAC查询条件同时包含rbac0和rbac2");
        ArgumentAssert.isFalse(rbac1Active && rbac2Active,
                "RBAC查询条件同时包含rbac1和rbac2");

        // 2. 只校验当前激活模型的分支，避免其他模型字段影响查询语义。
        if (RBACModelEnum.RBAC0.equals(model)) {
            ArgumentAssert.isTrue(rbac0Active, "RBAC0查询条件不能为空");
            validateRbac0(query.getRbac0());
        } else if (RBACModelEnum.RBAC1.equals(model)) {
            ArgumentAssert.isTrue(rbac1Active, "RBAC1查询条件不能为空");
            validateRbac1(query.getRbac1());
        } else {
            ArgumentAssert.isTrue(rbac2Active, "RBAC2查询条件不能为空");
            validateRbac2(query.getRbac2());
        }
    }

    private void validateRbac0(Rbac0Criteria query) {
        validateOrganization(query.getOrganization());
        validateEnterprise(query.getEnterprise());
        boolean organizationCriteria = hasOrganizationCriteria(query.getOrganization());
        boolean enterpriseCriteria = hasEnterpriseCriteria(query.getEnterprise());
        ArgumentAssert.isTrue(organizationCriteria
                        || enterpriseCriteria
                        || hasIds(query.getRoleIdList())
                        || hasIds(query.getStationIdList()),
                "RBAC0查询条件至少需要一个筛选字段");
        validateIds(query.getRoleIdList());
        validateIds(query.getStationIdList());
    }

    private void validateRbac1(Rbac1Criteria query) {
        ArgumentAssert.isTrue(CollectionUtils.isNotEmpty(query.getOrganizationList()),
                "RBAC1查询条件至少需要一个组织角色组合");
        validateListSize(query.getOrganizationList());
        query.getOrganizationList().forEach(item -> ArgumentAssert.notNull(item,
                "RBAC1组织角色组合不能为空"));
        query.getOrganizationList().forEach(this::validateOrganizationRole);
    }

    private void validateRbac2(Rbac2Criteria query) {
        ArgumentAssert.isTrue(CollectionUtils.isNotEmpty(query.getDataList()),
                "RBAC2查询条件至少需要一个组织角色岗位组合");
        validateListSize(query.getDataList());
        query.getDataList().forEach(item -> ArgumentAssert.notNull(item,
                "RBAC2组织角色岗位组合不能为空"));
        query.getDataList().forEach(this::validateOrganizationRoleStation);
    }

    private void validateOrganizationRole(RbacOrganizationRoleCriteria query) {
        validateOrganization(query.getOrganization());
        ArgumentAssert.isTrue(hasOrganizationCriteria(query.getOrganization())
                        || hasIds(query.getRoleIdList()),
                "RBAC1组织角色组合至少需要一个筛选字段");
        validateIds(query.getRoleIdList());
    }

    private void validateOrganizationRoleStation(RbacOrganizationRoleStationCriteria query) {
        validateOrganization(query.getOrganization());
        ArgumentAssert.isTrue(hasOrganizationCriteria(query.getOrganization())
                        || hasIds(query.getRoleIdList())
                        || hasIds(query.getStationIdList()),
                "RBAC2组织角色岗位组合至少需要一个筛选字段");
        validateIds(query.getRoleIdList());
        validateIds(query.getStationIdList());
        // 角色和岗位如果分别来自不同组织，会放大命中范围；要求先提供组织边界。
        ArgumentAssert.isFalse(!hasOrganizationCriteria(query.getOrganization())
                        && hasIds(query.getRoleIdList()) && hasIds(query.getStationIdList()),
                "RBAC2同时查询角色和岗位时必须提供组织条件");
    }

    private boolean hasRbac0Criteria(Rbac0Criteria query) {
        return query != null && (hasOrganizationCriteria(query.getOrganization())
                || hasEnterpriseCriteria(query.getEnterprise())
                || hasIds(query.getRoleIdList())
                || hasIds(query.getStationIdList()));
    }

    private boolean hasRbac1Criteria(Rbac1Criteria query) {
        return query != null && CollectionUtils.isNotEmpty(query.getOrganizationList())
                && query.getOrganizationList().stream()
                .anyMatch(this::hasOrganizationRoleCriteria);
    }

    private boolean hasRbac2Criteria(Rbac2Criteria query) {
        return query != null && CollectionUtils.isNotEmpty(query.getDataList())
                && query.getDataList().stream()
                .anyMatch(this::hasOrganizationRoleStationCriteria);
    }

    private boolean hasOrganizationRoleCriteria(RbacOrganizationRoleCriteria query) {
        return query != null && (hasOrganizationCriteria(query.getOrganization())
                || hasIds(query.getRoleIdList()));
    }

    private boolean hasOrganizationRoleStationCriteria(RbacOrganizationRoleStationCriteria query) {
        return query != null && (hasOrganizationCriteria(query.getOrganization())
                || hasIds(query.getRoleIdList())
                || hasIds(query.getStationIdList()));
    }

    private boolean hasOrganizationCriteria(RbacOrganizationCriteria query) {
        return query != null && (query.getOrganizationId() != null
                || StringUtils.isNotBlank(query.getOrganizationName()));
    }

    private boolean hasEnterpriseCriteria(RbacEnterpriseCriteria query) {
        return query != null && (StringUtils.isNotBlank(query.getSocialCreditCode())
                || StringUtils.isNotBlank(query.getEnterpriseName()));
    }

    private void validateOrganization(RbacOrganizationCriteria query) {
        if (query != null) {
            validateName(query.getOrganizationName());
        }
    }

    private void validateEnterprise(RbacEnterpriseCriteria query) {
        if (query != null) {
            validateName(query.getEnterpriseName());
        }
    }

    private boolean hasIds(List<Long> ids) {
        return CollectionUtils.isNotEmpty(ids);
    }

    private void validateIds(List<Long> ids) {
        validateListSize(ids);
        if (CollectionUtils.isEmpty(ids)) {
            return;
        }
        ids.forEach(id -> ArgumentAssert.notNull(id, "角色/岗位ID不能为空"));
    }

}
