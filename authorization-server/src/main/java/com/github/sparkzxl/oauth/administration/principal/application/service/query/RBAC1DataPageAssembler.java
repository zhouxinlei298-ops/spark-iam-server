package com.github.sparkzxl.oauth.administration.principal.application.service.query;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.principal.application.convert.OrganizationConvert;
import com.github.sparkzxl.oauth.administration.principal.application.convert.RoleConvert;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserPageVO;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.OrganizationRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.RoleRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Organization;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RBAC1Data;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RBACData;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Role;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.UserRoleRelation;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.RBACModelEnum;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.RelationTypeEnum;
import org.springframework.stereotype.Component;

/**
 * RBAC1 分页数据装配器。
 *
 * <p>按组织聚合角色关系，批量读取组织和角色后为每个用户构建 RBAC1 权限快照。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see RBACDataPageAssembler
 * @see UserPageEnhanceContext
 */
@Component
@RequiredArgsConstructor
public class RBAC1DataPageAssembler implements RBACDataPageAssembler {

    private final OrganizationRepository organizationRepository;
    private final RoleRepository roleRepository;

    /**
     * 返回当前装配器支持的权限模型。
     *
     * @return RBAC1 权限模型
     */
    @Override
    public RBACModelEnum type() {
        return RBACModelEnum.RBAC1;
    }

    /**
     * 为 RBAC1 用户批量填充按组织聚合的权限快照。
     *
     * @param records 当前页用户记录
     * @param context 当前页共享的用户关系快照
     */
    @Override
    public void assemble(List<UserPageVO> records, UserPageEnhanceContext context) {
        if (CollectionUtils.isEmpty(records)) {
            return;
        }
        // 1. 批量加载组织与角色，循环内只做内存映射。
        Map<Long, Organization> organizationMap = loadOrganizations(records, context);
        Map<Long, Role> roleMap = loadRoles(records, context);
        // 2. 仅使用 organizationId 大于 0 的角色关系，全局关系不属于 RBAC1 组织层级。
        for (UserPageVO user : records) {
            Map<Long, List<UserRoleRelation>> byOrganization = context.getByUserId(user.getId()).stream()
                    .filter(relation -> RelationTypeEnum.ROLE.getCode().equals(relation.getRelationType()))
                    .filter(relation -> relation.getOrganizationId() != null && relation.getOrganizationId() > 0)
                    .collect(Collectors.groupingBy(UserRoleRelation::getOrganizationId));
            List<com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.OrganizationRoleData>
                    organizationList = new ArrayList<>();
            List<com.github.sparkzxl.oauth.administration.shared.domain.model.bo.RoleInfo> allRoles = new ArrayList<>();
            byOrganization.forEach((organizationId, relations) -> {
                Organization organization = organizationMap.get(organizationId);
                if (organization == null) {
                    return;
                }
                com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.OrganizationRoleData data =
            new com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.OrganizationRoleData();
                data.setId(String.valueOf(organization.getId()));
                data.setType(organization.getOrganizationType());
                data.setTypeName(organization.getOrganizationTypeName());
                data.setName(organization.getLabel());
                List<com.github.sparkzxl.oauth.administration.shared.domain.model.bo.RoleInfo> roleList =
                        relations.stream()
                                .map(relation -> roleMap.get(parseId(relation.getRelationId())))
                                .filter(Objects::nonNull)
                                .map(RoleConvert.INSTANCE::convertRoleInfo)
                                .collect(Collectors.toList());
                data.setRoleList(roleList);
                organizationList.add(data);
                allRoles.addAll(roleList);
            });
            RBACData data = newData();
            RBAC1Data rbac1 = new RBAC1Data();
            rbac1.setOrganizationList(organizationList);
            rbac1.setRoleList(allRoles);
            data.setRbac1(rbac1);
            user.setRbacData(data);
        }
    }

    private Map<Long, Organization> loadOrganizations(List<UserPageVO> records,
                                                      UserPageEnhanceContext context) {
        Set<Long> ids = relationOrganizationIds(records, context);
        return ids.isEmpty() ? Collections.emptyMap() : toMap(organizationRepository.listByIds(ids),
                Organization::getId);
    }

    private Map<Long, Role> loadRoles(List<UserPageVO> records, UserPageEnhanceContext context) {
        Set<Long> ids = records.stream()
                .flatMap(user -> context.getByUserId(user.getId()).stream())
                .filter(relation -> RelationTypeEnum.ROLE.getCode().equals(relation.getRelationType()))
                .map(UserRoleRelation::getRelationId)
                .filter(StringUtils::isNotBlank)
                .map(Long::valueOf)
                .collect(Collectors.toSet());
        return ids.isEmpty() ? Collections.emptyMap() : toMap(roleRepository.listByIds(ids), Role::getId);
    }

    private Set<Long> relationOrganizationIds(List<UserPageVO> records, UserPageEnhanceContext context) {
        return records.stream()
                .flatMap(user -> context.getByUserId(user.getId()).stream())
                .filter(relation -> RelationTypeEnum.ROLE.getCode().equals(relation.getRelationType()))
                .map(UserRoleRelation::getOrganizationId)
                .filter(organizationId -> organizationId != null && organizationId > 0)
                .collect(Collectors.toSet());
    }

    private <T> Map<Long, T> toMap(Collection<T> values, java.util.function.Function<T, Long> key) {
        return values.stream().collect(Collectors.toMap(key, value -> value));
    }

    private Long parseId(String value) {
        return StringUtils.isBlank(value) ? null : Long.valueOf(value);
    }

    private RBACData newData() {
        RBACData data = new RBACData();
        data.setRbacModel(type().getCode());
        data.setRbacModelName(type().getName());
        return data;
    }
}
