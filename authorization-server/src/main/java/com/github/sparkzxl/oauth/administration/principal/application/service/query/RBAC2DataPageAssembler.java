package com.github.sparkzxl.oauth.administration.principal.application.service.query;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.principal.application.convert.OrganizationConvert;
import com.github.sparkzxl.oauth.administration.principal.application.convert.RoleConvert;
import com.github.sparkzxl.oauth.administration.principal.application.convert.StationConvert;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserPageVO;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.OrganizationRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.RoleRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.StationRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Organization;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.OrganizationRoleStationData;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RBAC2Data;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RBACData;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Role;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Station;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.UserRoleRelation;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.RBACModelEnum;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.RelationTypeEnum;
import org.springframework.stereotype.Component;

/**
 * RBAC2 分页数据装配器。
 *
 * <p>按组织聚合角色和岗位关系，批量读取组织、角色和岗位后为每个用户构建 RBAC2 权限快照。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see RBACDataPageAssembler
 * @see UserPageEnhanceContext
 */
@Component
@RequiredArgsConstructor
public class RBAC2DataPageAssembler implements RBACDataPageAssembler {

    private final OrganizationRepository organizationRepository;
    private final RoleRepository roleRepository;
    private final StationRepository stationRepository;

    /**
     * 返回当前装配器支持的权限模型。
     *
     * @return RBAC2 权限模型
     */
    @Override
    public RBACModelEnum type() {
        return RBACModelEnum.RBAC2;
    }

    /**
     * 为 RBAC2 用户批量填充按组织聚合的角色和岗位快照。
     *
     * @param records 当前页用户记录
     * @param context 当前页共享的用户关系快照
     */
    @Override
    public void assemble(List<UserPageVO> records, UserPageEnhanceContext context) {
        if (CollectionUtils.isEmpty(records)) {
            return;
        }
        // 1. 一次性加载本页需要的组织、角色和岗位。
        Map<Long, Organization> organizationMap = loadOrganizations(records, context);
        Map<Long, Role> roleMap = loadRoles(records, context);
        Map<Long, Station> stationMap = loadStations(records, context);

        // 2. 角色和岗位按 organizationId 分组，确保输出保持组织边界。
        for (UserPageVO user : records) {
            Map<Long, List<UserRoleRelation>> byOrganization = context.getByUserId(user.getId()).stream()
                    .filter(relation -> roleOrStation(relation))
                    .filter(relation -> relation.getOrganizationId() != null && relation.getOrganizationId() > 0)
                    .collect(Collectors.groupingBy(UserRoleRelation::getOrganizationId));
            List<OrganizationRoleStationData> dataList = new ArrayList<>();
            for (Map.Entry<Long, List<UserRoleRelation>> entry : byOrganization.entrySet()) {
                Organization organization = organizationMap.get(entry.getKey());
                if (organization == null) {
                    continue;
                }
                OrganizationRoleStationData item = new OrganizationRoleStationData();
                item.setOrganization(OrganizationConvert.INSTANCE.convertOrganizationInfo(organization));
                item.setRoleList(entry.getValue().stream()
                        .filter(relation -> RelationTypeEnum.ROLE.getCode().equals(relation.getRelationType()))
                        .map(relation -> roleMap.get(parseId(relation.getRelationId())))
                        .filter(Objects::nonNull)
                        .map(RoleConvert.INSTANCE::convertRoleInfo)
                        .collect(Collectors.toList()));
                item.setStationList(entry.getValue().stream()
                        .filter(relation -> RelationTypeEnum.STATION.getCode().equals(relation.getRelationType()))
                        .map(relation -> stationMap.get(parseId(relation.getRelationId())))
                        .filter(Objects::nonNull)
                        .map(StationConvert.INSTANCE::convertStationInfo)
                        .collect(Collectors.toList()));
                dataList.add(item);
            }
            RBACData data = newData();
            RBAC2Data rbac2 = new RBAC2Data();
            rbac2.setDataList(dataList);
            rbac2.setData(dataList.isEmpty() ? null : dataList.get(0));
            data.setRbac2(rbac2);
            user.setRbacData(data);
        }
    }

    private Map<Long, Organization> loadOrganizations(List<UserPageVO> records,
                                                      UserPageEnhanceContext context) {
        Set<Long> ids = organizationIds(records, context);
        return ids.isEmpty() ? Collections.emptyMap()
                : toMap(organizationRepository.listByIds(ids), Organization::getId);
    }

    private Map<Long, Role> loadRoles(List<UserPageVO> records, UserPageEnhanceContext context) {
        Set<Long> ids = relationIds(records, context, RelationTypeEnum.ROLE.getCode());
        return ids.isEmpty() ? Collections.emptyMap()
                : toMap(roleRepository.listByIds(ids), Role::getId);
    }

    private Map<Long, Station> loadStations(List<UserPageVO> records, UserPageEnhanceContext context) {
        Set<Long> ids = relationIds(records, context, RelationTypeEnum.STATION.getCode());
        return ids.isEmpty() ? Collections.emptyMap()
                : toMap(stationRepository.listByIds(ids), Station::getId);
    }

    private Set<Long> organizationIds(List<UserPageVO> records, UserPageEnhanceContext context) {
        return records.stream()
                .flatMap(user -> context.getByUserId(user.getId()).stream())
                .filter(this::roleOrStation)
                .map(UserRoleRelation::getOrganizationId)
                .filter(organizationId -> organizationId != null && organizationId > 0)
                .collect(Collectors.toSet());
    }

    private Set<Long> relationIds(List<UserPageVO> records,
                                  UserPageEnhanceContext context,
                                  String relationType) {
        return records.stream()
                .flatMap(user -> context.getByUserId(user.getId()).stream())
                .filter(relation -> relationType.equals(relation.getRelationType()))
                .map(UserRoleRelation::getRelationId)
                .filter(StringUtils::isNotBlank)
                .map(Long::valueOf)
                .collect(Collectors.toSet());
    }

    private boolean roleOrStation(UserRoleRelation relation) {
        return RelationTypeEnum.ROLE.getCode().equals(relation.getRelationType())
                || RelationTypeEnum.STATION.getCode().equals(relation.getRelationType());
    }

    private <T> Map<Long, T> toMap(Collection<T> values, Function<T, Long> key) {
        if (CollectionUtils.isEmpty((Collection<?>) values)) {
            return Collections.emptyMap();
        }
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
