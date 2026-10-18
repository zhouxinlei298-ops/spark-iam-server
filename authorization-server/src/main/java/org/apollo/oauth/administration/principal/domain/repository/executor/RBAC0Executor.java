package org.apollo.oauth.administration.principal.domain.repository.executor;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.google.common.collect.Lists;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.principal.application.convert.RoleConvert;
import org.apollo.oauth.administration.principal.application.model.RBAC0DTO;
import org.apollo.oauth.administration.principal.application.model.RBACDTO;
import org.apollo.oauth.administration.principal.infrastructure.entity.RBAC0Data;
import org.apollo.oauth.administration.principal.infrastructure.entity.RBACData;
import org.apollo.oauth.administration.principal.infrastructure.entity.Role;
import org.apollo.oauth.administration.principal.domain.repository.UserRoleRelationRepository;
import org.apollo.oauth.administration.principal.infrastructure.entity.User;
import org.apollo.oauth.administration.principal.infrastructure.entity.UserRoleRelation;
import org.apollo.oauth.administration.principal.application.convert.EnterpriseConvert;
import org.apollo.oauth.administration.principal.application.convert.OrganizationConvert;
import org.apollo.oauth.administration.principal.application.convert.StationConvert;
import org.apollo.oauth.administration.principal.domain.repository.OrganizationRepository;
import org.apollo.oauth.administration.principal.infrastructure.entity.Enterprise;
import org.apollo.oauth.administration.principal.infrastructure.entity.Organization;
import org.apollo.oauth.administration.principal.infrastructure.entity.Station;
import org.apollo.oauth.administration.shared.domain.constant.enums.RBACModelEnum;
import org.apollo.oauth.administration.shared.domain.constant.enums.RelationTypeEnum;
import org.apollo.oauth.administration.shared.domain.constant.enums.UserTypeEnum;
import org.apollo.oauth.administration.shared.domain.model.bo.EnterpriseInfo;
import org.apollo.oauth.administration.shared.domain.model.bo.OrganizationInfo;
import org.apollo.oauth.administration.shared.domain.model.bo.RoleInfo;
import org.apollo.oauth.administration.shared.domain.model.bo.StationInfo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * RBAC0基本模型(用户-角色-权限模型)执行器
 *
 * @author zhouxinlei
 * @since 2025-02-24 14:41:21
 */
@Component
public class RBAC0Executor extends AbstractRBACExecutor {

    private final static Long DEFAULT_ORGANIZATION_ID = 0L;

    @Autowired
    private OrganizationRepository organizationRepository;
    @Autowired
    private UserRoleRelationRepository userRoleRelationRepository;


    @Autowired
    private org.apollo.oauth.administration.principal.domain.query.RbacMembershipQuery rbacMembershipQuery;

    /**
     * {@inheritDoc}
     */
    @Override
    public RBACData queryRbacData(Long id, String userType, Long organizationId) {
        RBACData rbacData = new RBACData();
        rbacData.setRbacModel(type().getCode());
        rbacData.setRbacModelName(type().getName());
        RBAC0Data rbac0 = new RBAC0Data();
        if (UserTypeEnum.ENTERPRISE.getCode().equals(userType)) {
            EnterpriseInfo enterpriseInfo = org.apollo.oauth.administration.principal.application.convert.MembershipSnapshotConvert.INSTANCE.enterprise(rbacMembershipQuery.getEnterpriseByUserId(id, RBAC0Executor.DEFAULT_ORGANIZATION_ID));
            rbac0.setEnterprise(enterpriseInfo);
        } else if (ObjectUtils.isNotEmpty(organizationId)) {
            Organization organization = organizationRepository.getByIdCache(organizationId);
            OrganizationInfo organizationInfo = OrganizationConvert.INSTANCE.convertOrganizationInfo(organization);
            rbac0.setOrganization(organizationInfo);
        }

        // 优化：并行查询角色和岗位数据
        CompletableFuture<List<RoleInfo>> roleFuture = CompletableFuture.supplyAsync(() -> {
            return org.apollo.oauth.administration.principal.application.convert.MembershipSnapshotConvert.INSTANCE.roles(rbacMembershipQuery.roleListByUserId(id, DEFAULT_ORGANIZATION_ID));
        }, rbacExecutorService);

        CompletableFuture<List<StationInfo>> stationFuture = CompletableFuture.supplyAsync(() -> {
            return org.apollo.oauth.administration.principal.application.convert.MembershipSnapshotConvert.INSTANCE.stations(rbacMembershipQuery.stationListByUserId(id, DEFAULT_ORGANIZATION_ID));
        }, rbacExecutorService);

        // 等待所有查询完成
        CompletableFuture.allOf(roleFuture, stationFuture).join();

        try {
            rbac0.setRoleList(roleFuture.get());
            rbac0.setStationList(stationFuture.get());
        } catch (InterruptedException | java.util.concurrent.ExecutionException e) {
            throw new RuntimeException("查询用户RBAC0数据失败", e);
        }

        stripAuditFields(rbac0);
        rbacData.setRbac0(rbac0);
        return rbacData;
    }


    @Override
    void handleSaveRbacData(User user, RBACDTO rbacDto) {
        RBAC0DTO rbac0 = rbacDto.getRbac0();
        if (ObjectUtils.isEmpty(rbac0)) {
            return;
        }
        Long userId = user.getId();
        userRoleRelationRepository.remove(new LambdaQueryWrapper<UserRoleRelation>()
                .eq(UserRoleRelation::getUserId, userId));

        List<UserRoleRelation> userRoleRelationList = Lists.newArrayList();

        // 添加岗位关联
        addRelations(userRoleRelationList, userId, rbac0.getStationIdList(), RelationTypeEnum.STATION.getCode());

        // 添加角色关联
        addRelations(userRoleRelationList, userId, rbac0.getRoleIdList(), RelationTypeEnum.ROLE.getCode());

        // 添加企业关联
        String socialCreditCode = rbac0.getSocialCreditCode();
        if (StringUtils.isNotEmpty(socialCreditCode)) {
            UserRoleRelation userRoleRelation = new UserRoleRelation();
            userRoleRelation.setUserId(userId);
            userRoleRelation.setOrganizationId(DEFAULT_ORGANIZATION_ID);
            userRoleRelation.setRelationType(RelationTypeEnum.ENTERPRISE.getCode());
            userRoleRelation.setRelationId(socialCreditCode);
            userRoleRelationList.add(userRoleRelation);
        }

        if (CollectionUtils.isNotEmpty(userRoleRelationList)) {
            userRoleRelationRepository.saveBatch(userRoleRelationList);
        }
    }

    /**
     * 添加用户角色/岗位关联关系
     *
     * @param relationList 关联关系列表
     * @param userId       用户ID
     * @param ids          角色/岗位ID列表
     * @param relationType 关系类型
     */
    private void addRelations(List<UserRoleRelation> relationList, Long userId, List<Long> ids, String relationType) {
        buildUserRoleRelation(relationList, userId, DEFAULT_ORGANIZATION_ID, ids, relationType);
    }

    /**
     * 清除缓存对象中的审计字段（createdAt / createdBy），减小 Redis 存储体积
     *
     * @param rbac0 RBAC0数据对象
     */
    protected void stripAuditFields(RBAC0Data rbac0) {
        if (rbac0 == null) {
            return;
        }
        stripAuditFields(rbac0.getOrganization());
        if (rbac0.getRoleList() != null) {
            rbac0.getRoleList().forEach(this::stripAuditFields);
        }
        if (rbac0.getStationList() != null) {
            rbac0.getStationList().forEach(this::stripAuditFields);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RBACModelEnum type() {
        return RBACModelEnum.RBAC0;
    }

}
