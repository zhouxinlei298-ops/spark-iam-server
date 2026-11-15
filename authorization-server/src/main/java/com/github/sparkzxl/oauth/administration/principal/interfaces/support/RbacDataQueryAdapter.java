package com.github.sparkzxl.oauth.administration.principal.interfaces.support;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import com.github.sparkzxl.integration.admin.api.principal.user.query.*;
import com.github.sparkzxl.oauth.administration.principal.domain.query.Rbac0Criteria;
import com.github.sparkzxl.oauth.administration.principal.domain.query.Rbac1Criteria;
import com.github.sparkzxl.oauth.administration.principal.domain.query.Rbac2Criteria;
import com.github.sparkzxl.oauth.administration.principal.domain.query.RbacDataCriteria;
import com.github.sparkzxl.oauth.administration.principal.domain.query.RbacEnterpriseCriteria;
import com.github.sparkzxl.oauth.administration.principal.domain.query.RbacMatchMode;
import com.github.sparkzxl.oauth.administration.principal.domain.query.RbacOrganizationCriteria;
import com.github.sparkzxl.oauth.administration.principal.domain.query.RbacOrganizationRoleCriteria;
import com.github.sparkzxl.oauth.administration.principal.domain.query.RbacOrganizationRoleStationCriteria;

/**
 * 将 Administration 公开 RBAC 查询契约转换为 principal 内部查询模型。
 *
 * <p>公开 SDK 契约只允许在 {@code interfaces} 适配层出现；转换后下游应用、领域和基础设施
 * 只依赖进程内模型，避免服务端内部实现与对外 SDK 版本耦合。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see RbacDataCriteria
 * @see com.github.sparkzxl.integration.admin.api.principal.user.query.RBACDataQuery
 */
public final class RbacDataQueryAdapter {

    private RbacDataQueryAdapter() {
    }

    /**
     * 转换公开 RBAC 查询条件为内部模型。
     *
     * @param source 公开 SDK 查询条件；为空时返回 null
     * @return principal 内部查询模型
     */
    public static RbacDataCriteria toInternal(RBACDataQuery source) {
        if (source == null) {
            return null;
        }
        return RbacDataCriteria.builder()
                .rbacModel(source.getRbacModel())
                .rbac0(toInternal(source.getRbac0()))
                .rbac1(toInternal(source.getRbac1()))
                .rbac2(toInternal(source.getRbac2()))
                .build();
    }

    private static Rbac0Criteria toInternal(RBAC0Query source) {
        if (source == null) {
            return null;
        }
        return Rbac0Criteria.builder()
                .organization(toInternal(source.getOrganization()))
                .enterprise(toInternal(source.getEnterprise()))
                .roleIdList(copyIds(source.getRoleIdList()))
                .stationIdList(copyIds(source.getStationIdList()))
                .build();
    }

    private static Rbac1Criteria toInternal(RBAC1Query source) {
        if (source == null) {
            return null;
        }
        Rbac1Criteria.Rbac1CriteriaBuilder builder = Rbac1Criteria.builder()
                .organizationList(source.getOrganizationList() == null ? null
                        : source.getOrganizationList().stream()
                        .map(RbacDataQueryAdapter::toInternal)
                        .collect(Collectors.toList()));
        if (source.getOrganizationMatchMode() != null) {
            builder.organizationMatchMode(toInternal(source.getOrganizationMatchMode()));
        }
        return builder.build();
    }

    private static Rbac2Criteria toInternal(RBAC2Query source) {
        if (source == null) {
            return null;
        }
        Rbac2Criteria.Rbac2CriteriaBuilder builder = Rbac2Criteria.builder()
                .dataList(source.getDataList() == null ? null
                        : source.getDataList().stream()
                        .map(RbacDataQueryAdapter::toInternal)
                        .collect(Collectors.toList()));
        if (source.getOrganizationMatchMode() != null) {
            builder.organizationMatchMode(toInternal(source.getOrganizationMatchMode()));
        }
        return builder.build();
    }

    private static RbacOrganizationRoleCriteria toInternal(OrganizationRoleQuery source) {
        if (source == null) {
            return null;
        }
        return RbacOrganizationRoleCriteria.builder()
                .organization(toInternal(source.getOrganization()))
                .roleIdList(copyIds(source.getRoleIdList()))
                .build();
    }

    private static RbacOrganizationRoleStationCriteria toInternal(OrganizationRoleStationQuery source) {
        if (source == null) {
            return null;
        }
        return RbacOrganizationRoleStationCriteria.builder()
                .organization(toInternal(source.getOrganization()))
                .roleIdList(copyIds(source.getRoleIdList()))
                .stationIdList(copyIds(source.getStationIdList()))
                .build();
    }

    private static RbacOrganizationCriteria toInternal(OrganizationQuery source) {
        if (source == null) {
            return null;
        }
        return RbacOrganizationCriteria.builder()
                .organizationId(source.getOrganizationId())
                .organizationName(source.getOrganizationName())
                .build();
    }

    private static RbacEnterpriseCriteria toInternal(EnterpriseQuery source) {
        if (source == null) {
            return null;
        }
        return RbacEnterpriseCriteria.builder()
                .socialCreditCode(source.getSocialCreditCode())
                .enterpriseName(source.getEnterpriseName())
                .build();
    }

    private static RbacMatchMode toInternal(MatchMode source) {
        return RbacMatchMode.valueOf(source.name());
    }

    private static List<Long> copyIds(List<Long> source) {
        return source == null ? null : new ArrayList<>(source);
    }
}
