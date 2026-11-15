package com.github.sparkzxl.oauth.administration.principal.domain.repository.executor;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.google.common.collect.Lists;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.ObjectUtils;
import com.github.sparkzxl.oauth.administration.principal.application.convert.RoleConvert;
import com.github.sparkzxl.oauth.administration.principal.application.model.RBAC2DTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RBACDTO;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.RoleRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RBAC2Data;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RBACData;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Role;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRoleRelationRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.UserRoleRelation;
import com.github.sparkzxl.oauth.administration.principal.application.convert.OrganizationConvert;
import com.github.sparkzxl.oauth.administration.principal.application.convert.StationConvert;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationRoleStationDTO;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.OrganizationRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.StationRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Organization;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.OrganizationRoleStationData;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Station;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.RBACModelEnum;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.RelationTypeEnum;
import com.github.sparkzxl.oauth.administration.shared.domain.model.bo.RoleInfo;
import com.github.sparkzxl.oauth.administration.shared.domain.model.bo.StationInfo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 角色限制模型(用户-组织-岗位-角色-权限模型)执行器
 *
 * @author zhouxinlei
 * @since 2025-02-24 14:41:21
 */
@Component
public class RBAC2Executor extends AbstractRBACExecutor {

    @Autowired
    private RoleRepository roleRepository;
    @Autowired
    private StationRepository stationRepository;
    @Autowired
    private UserRoleRelationRepository userRoleRelationRepository;
    @Autowired
    private OrganizationRepository organizationRepository;


    /**
     * {@inheritDoc}
     */
    @Override
    public RBACData queryRbacData(Long id, String userType, Long organizationId) {
        RBACData rbacData = new RBACData();
        rbacData.setRbacModel(type().getCode());
        rbacData.setRbacModelName(type().getName());
        RBAC2Data rbac2 = new RBAC2Data();

        List<UserRoleRelation> userRoleRelationList = userRoleRelationRepository.listByUserId(id);
        if (CollectionUtils.isEmpty(userRoleRelationList)) {
            rbac2.setDataList(Collections.emptyList());
            rbacData.setRbac2(rbac2);
            return rbacData;
        }

        // 优化：单次遍历，同时收集角色和岗位关联
        Map<Long, Set<Long>> orgRoleMap = new HashMap<>();
        Map<Long, Set<Long>> orgStationMap = new HashMap<>();
        String roleCode = RelationTypeEnum.ROLE.getCode();
        String stationCode = RelationTypeEnum.STATION.getCode();

        for (UserRoleRelation relation : userRoleRelationList) {
            Long orgId = relation.getOrganizationId();
            String relationType = relation.getRelationType();
            String relationId = relation.getRelationId();

            if (roleCode.equals(relationType)) {
                orgRoleMap.computeIfAbsent(orgId, k -> new HashSet<>())
                        .add(Long.valueOf(relationId));
            } else if (stationCode.equals(relationType)) {
                orgStationMap.computeIfAbsent(orgId, k -> new HashSet<>())
                        .add(Long.valueOf(relationId));
            }
        }

        // 从两个 Map 的 keySet 收集组织ID（HashSet 自动去重）
        Set<Long> organizationIds = new HashSet<>();
        organizationIds.addAll(orgRoleMap.keySet());
        organizationIds.addAll(orgStationMap.keySet());

        // 优化：并行查询组织、角色、岗位数据
        CompletableFuture<List<Organization>> orgFuture = CompletableFuture.supplyAsync(() ->
                organizationRepository.listByIds(organizationIds), rbacExecutorService);

        CompletableFuture<Map<Long, Role>> roleFuture = CompletableFuture.supplyAsync(() -> {
            Set<Long> allRoleIds = orgRoleMap.values().stream()
                    .flatMap(Collection::stream).collect(Collectors.toSet());
            return roleRepository.listByIds(allRoleIds).stream()
                    .collect(Collectors.toMap(Role::getId, Function.identity()));
        }, rbacExecutorService);

        CompletableFuture<Map<Long, Station>> stationFuture = CompletableFuture.supplyAsync(() -> {
            Set<Long> allStationIds = orgStationMap.values().stream()
                    .flatMap(Collection::stream).collect(Collectors.toSet());
            return stationRepository.listByIds(allStationIds).stream()
                    .collect(Collectors.toMap(Station::getId, Function.identity()));
        }, rbacExecutorService);

        // 等待所有查询完成
        CompletableFuture.allOf(orgFuture, roleFuture, stationFuture).join();

        try {
            List<Organization> organizationList = orgFuture.get();
            Map<Long, Role> roleMap = roleFuture.get();
            Map<Long, Station> stationMap = stationFuture.get();

            // 组装组织-角色-岗位数据
            List<OrganizationRoleStationData> orgRoleStationList = organizationList.stream()
                    .map(organization -> {
                        OrganizationRoleStationData data = new OrganizationRoleStationData();
                        data.setOrganization(OrganizationConvert.INSTANCE.convertOrganizationInfo(organization));

                        // 处理角色列表
                        List<RoleInfo> roleInfos = Optional.ofNullable(orgRoleMap.get(organization.getId()))
                                .orElse(Collections.emptySet())
                                .stream()
                                .map(roleMap::get)
                                .filter(Objects::nonNull) // 过滤无效角色
                                .map(RoleConvert.INSTANCE::convertRoleInfo)
                                .collect(Collectors.toList());
                        data.setRoleList(roleInfos);

                        // 处理岗位列表
                        List<StationInfo> stationInfos = Optional.ofNullable(orgStationMap.get(organization.getId()))
                                .orElse(Collections.emptySet())
                                .stream()
                                .map(stationMap::get)
                                .filter(Objects::nonNull) // 过滤无效岗位
                                .map(StationConvert.INSTANCE::convertStationInfo)
                                .collect(Collectors.toList());
                        data.setStationList(stationInfos);

                        return data;
                    })
                    .collect(Collectors.toList());

            // 设置数据并避免空指针
            rbac2.setDataList(orgRoleStationList);
            rbac2.setData(CollectionUtils.isEmpty(orgRoleStationList) ? null : orgRoleStationList.get(0));
            stripAuditFields(rbac2);
            rbacData.setRbac2(rbac2);

            return rbacData;
        } catch (InterruptedException | java.util.concurrent.ExecutionException e) {
            throw new RuntimeException("查询用户RBAC数据失败", e);
        }
    }

    /**
     * 清除缓存对象中的审计字段（createdAt / createdBy），减小 Redis 存储体积
     */
    protected void stripAuditFields(RBAC2Data rbac2) {
        if (rbac2 == null || rbac2.getDataList() == null) {
            return;
        }
        rbac2.getDataList().forEach(data -> {
            stripAuditFields(data.getOrganization());
            if (data.getRoleList() != null) {
                data.getRoleList().forEach(this::stripAuditFields);
            }
            if (data.getStationList() != null) {
                data.getStationList().forEach(this::stripAuditFields);
            }
        });
    }

    @Override
    void handleSaveRbacData(User user, RBACDTO rbacDto) {
        RBAC2DTO rbac2 = rbacDto.getRbac2();
        if (ObjectUtils.isEmpty(rbac2)) {
            return;
        }
        Long userId = user.getId();
        userRoleRelationRepository.remove(new LambdaQueryWrapper<UserRoleRelation>()
                .eq(UserRoleRelation::getUserId, userId));

        List<UserRoleRelation> userRoleRelationList = Lists.newArrayList();
        List<OrganizationRoleStationDTO> dataList = rbac2.getDataList();
        if (CollectionUtils.isNotEmpty(dataList)) {
            for (OrganizationRoleStationDTO organizationRoleStation : dataList) {
                Long organizationId = organizationRoleStation.getOrganizationId();
                // 添加角色关联
                addRelations(userRoleRelationList, userId, organizationId,
                        organizationRoleStation.getRoleIdList(), RelationTypeEnum.ROLE.getCode());
                // 添加岗位关联
                addRelations(userRoleRelationList, userId, organizationId,
                        organizationRoleStation.getStationIdList(), RelationTypeEnum.STATION.getCode());
            }
        }
        if (CollectionUtils.isNotEmpty(userRoleRelationList)) {
            userRoleRelationRepository.saveBatch(userRoleRelationList);
        }
    }

    /**
     * 添加用户角色/岗位关联关系
     *
     * @param relationList   关联关系列表
     * @param userId         用户ID
     * @param organizationId 组织ID
     * @param ids            角色/岗位ID列表
     * @param relationType   关系类型
     */
    private void addRelations(List<UserRoleRelation> relationList, Long userId, Long organizationId,
                              List<Long> ids, String relationType) {
        buildUserRoleRelation(relationList, userId, organizationId, ids, relationType);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RBACModelEnum type() {
        return RBACModelEnum.RBAC2;
    }

}
