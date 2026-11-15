package com.github.sparkzxl.oauth.administration.principal.application.service.query;

import java.util.ArrayList;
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
import com.github.sparkzxl.oauth.administration.principal.application.convert.EnterpriseConvert;
import com.github.sparkzxl.oauth.administration.principal.application.convert.OrganizationConvert;
import com.github.sparkzxl.oauth.administration.principal.application.convert.RoleConvert;
import com.github.sparkzxl.oauth.administration.principal.application.convert.StationConvert;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserPageVO;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.EnterpriseRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.OrganizationRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.RoleRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.StationRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Enterprise;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Organization;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RBAC0Data;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RBACData;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Role;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Station;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.UserRoleRelation;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.RBACModelEnum;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.RelationTypeEnum;
import org.springframework.stereotype.Component;

/**
 * RBAC0 分页数据装配器。
 *
 * <p>先批量读取本页需要的组织、企业、角色和岗位，再按用户自身 RBAC0 模型组装权限快照，
 * 避免逐用户查询造成 N+1。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see RBACDataPageAssembler
 * @see UserPageEnhanceContext
 */
@Component
@RequiredArgsConstructor
public class RBAC0DataPageAssembler implements RBACDataPageAssembler {

    private final OrganizationRepository organizationRepository;
    private final EnterpriseRepository enterpriseRepository;
    private final RoleRepository roleRepository;
    private final StationRepository stationRepository;

    /**
     * 返回当前装配器支持的权限模型。
     *
     * @return RBAC0 权限模型
     */
    @Override
    public RBACModelEnum type() {
        return RBACModelEnum.RBAC0;
    }

    /**
     * 为 RBAC0 用户批量填充权限快照。
     *
     * @param records 当前页用户记录
     * @param context 当前页共享的用户关系快照
     */
    @Override
    public void assemble(List<UserPageVO> records, UserPageEnhanceContext context) {
        if (CollectionUtils.isEmpty(records)) {
            return;
        }
        // 1. 先收集本页涉及的全部关联对象，避免在用户循环内重复访问数据库。
        Map<Long, Organization> organizationMap = loadOrganizations(records);
        Map<String, Enterprise> enterpriseMap = loadEnterprises(records, context);
        Map<Long, Role> roleMap = loadRoles(records, context);
        Map<Long, Station> stationMap = loadStations(records, context);

        // 2. 每个用户只装配自己的关系，防止同页不同用户的数据串用。
        for (UserPageVO user : records) {
            RBACData data = newData();
            RBAC0Data rbac0 = new RBAC0Data();
            rbac0.setOrganization(OrganizationConvert.INSTANCE.convertOrganizationInfo(
                    organizationMap.get(user.getOrganizationId())));
            List<UserRoleRelation> relations = context.getByUserId(user.getId());
            List<String> socialCreditCodes = relations.stream()
                    .filter(this::enterpriseRelation)
                    .map(UserRoleRelation::getRelationId)
                    .collect(Collectors.toList());
            if (socialCreditCodes.size() == 1) {
                rbac0.setEnterprise(EnterpriseConvert.INSTANCE.convertEnterpriseInfo(
                        enterpriseMap.get(socialCreditCodes.get(0))));
            }
            rbac0.setRoleList(convertRelations(relations, RelationTypeEnum.ROLE.getCode(),
                    roleMap, RoleConvert.INSTANCE::convertRoleInfo));
            rbac0.setStationList(convertRelations(relations, RelationTypeEnum.STATION.getCode(),
                    stationMap, StationConvert.INSTANCE::convertStationInfo));
            data.setRbac0(rbac0);
            user.setRbacData(data);
        }
    }

    private Map<Long, Organization> loadOrganizations(List<UserPageVO> records) {
        List<Long> organizationIds = records.stream()
                .map(UserPageVO::getOrganizationId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        if (organizationIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return organizationRepository.listByIds(organizationIds).stream()
                .collect(Collectors.toMap(Organization::getId, value -> value));
    }

    private Map<String, Enterprise> loadEnterprises(List<UserPageVO> records,
                                                    UserPageEnhanceContext context) {
        Set<String> socialCreditCodes = new HashSet<>();
        records.forEach(user -> context.getByUserId(user.getId()).stream()
                .filter(this::enterpriseRelation)
                .map(UserRoleRelation::getRelationId)
                .filter(StringUtils::isNotBlank)
                .forEach(socialCreditCodes::add));
        if (socialCreditCodes.isEmpty()) {
            return Collections.emptyMap();
        }
        return enterpriseRepository.listBySocialCreditCode(new ArrayList<>(socialCreditCodes))
                .stream()
                .collect(Collectors.toMap(Enterprise::getSocialCreditCode, value -> value));
    }

    private Map<Long, Role> loadRoles(List<UserPageVO> records, UserPageEnhanceContext context) {
        Set<Long> roleIds = collectRelationIds(records, context, RelationTypeEnum.ROLE.getCode());
        if (roleIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return roleRepository.listByIds(roleIds).stream()
                .collect(Collectors.toMap(Role::getId, value -> value));
    }

    private Map<Long, Station> loadStations(List<UserPageVO> records, UserPageEnhanceContext context) {
        Set<Long> stationIds = collectRelationIds(records, context, RelationTypeEnum.STATION.getCode());
        if (stationIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return stationRepository.listByIds(stationIds).stream()
                .collect(Collectors.toMap(Station::getId, value -> value));
    }

    private Set<Long> collectRelationIds(List<UserPageVO> records,
                                         UserPageEnhanceContext context,
                                         String relationType) {
        Set<Long> ids = new HashSet<>();
        records.forEach(user -> context.getByUserId(user.getId()).stream()
                .filter(relation -> relationType.equals(relation.getRelationType()))
                .map(UserRoleRelation::getRelationId)
                .filter(StringUtils::isNotBlank)
                .forEach(value -> ids.add(Long.valueOf(value))));
        return ids;
    }

    private <S, T> List<T> convertRelations(List<UserRoleRelation> relations,
                                            String relationType,
                                            Map<Long, S> sourceMap,
                                            java.util.function.Function<S, T> converter) {
        List<T> result = new ArrayList<>();
        relations.stream()
                .filter(relation -> relationType.equals(relation.getRelationType()))
                .map(relation -> sourceMap.get(parseId(relation.getRelationId())))
                .filter(Objects::nonNull)
                .map(converter)
                .forEach(result::add);
        return result;
    }

    private Long parseId(String relationId) {
        return StringUtils.isBlank(relationId) ? null : Long.valueOf(relationId);
    }

    private boolean enterpriseRelation(UserRoleRelation relation) {
        return RelationTypeEnum.ENTERPRISE.getCode().equals(relation.getRelationType())
                && Long.valueOf(0L).equals(relation.getOrganizationId());
    }

    private RBACData newData() {
        RBACData data = new RBACData();
        data.setRbacModel(type().getCode());
        data.setRbacModelName(type().getName());
        return data;
    }
}
