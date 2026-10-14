package org.apollo.oauth.administration.identity.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.List;
import org.apollo.oauth.administration.access.infrastructure.entity.*;
import org.apollo.oauth.administration.application.infrastructure.entity.*;
import org.apollo.oauth.administration.identity.infrastructure.entity.*;
import org.apollo.oauth.administration.organization.infrastructure.entity.*;
import org.apollo.oauth.administration.platform.infrastructure.entity.*;
import org.apollo.oauth.administration.sociallogin.infrastructure.entity.*;

/**
 * <p>
 * 用户角色关联表 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-01-06 16:38:04
 */
public interface UserRoleRelationRepository extends IService<UserRoleRelation> {

    /**
     * 根据用户 Id 查询企业信息
     *
     * @param userId         用户 Id
     * @param organizationId 组织 Id
     * @return Enterprise
     */
    Enterprise getEnterpriseByUserId(Long userId, long organizationId);

    /**
     * 根据用户 Id 查询角色列表
     *
     * @param userId         用户 Id
     * @param organizationId 组织 Id
     * @return List<Role>
     */
    List<Role> roleListByUserId(Long userId, long organizationId);

    /**
     * 根据用户 Id 查询岗位列表
     *
     * @param userId         用户 Id
     * @param organizationId 组织 Id
     * @return List<Station>
     */
    List<Station> stationListByUserId(Long userId, long organizationId);

    /**
     * 根据组织 Id 查询用户列表
     *
     * @param organizationIdList 组织 Id集合
     * @return List<User>
     */
    List<User> userListByOrganizationIdList(List<Long> organizationIdList);

    /**
     * 查询用户角色关联列表
     *
     * @param userId 用户 Id
     * @return List<UserRoleRelation>
     */
    List<UserRoleRelation> listByUserId(Long userId);

    /**
     * 根据用户 Id 集合批量查询用户角色关联列表（跨组织，不限定 organizationId）
     *
     * @param userIds 用户 Id 集合
     * @return List<UserRoleRelation>
     */
    List<UserRoleRelation> listByUserIds(List<Long> userIds);

    /**
     * 根据用户 Id 集合 + 组织 Id 批量查询用户角色关联列表
     *
     * @param userIds        用户 Id 集合
     * @param organizationId 组织 Id
     * @return List<UserRoleRelation>
     */
    List<UserRoleRelation> listByUserIdsAndOrganizationId(List<Long> userIds, long organizationId);

    /**
     * 根据统一社会信用代码列表查询企业用户列表
     *
     * @param socialCreditCodeList 统一社会信用代码列表
     * @return List<User>
     */
    List<User> userListBySocialCreditCodeList(List<String> socialCreditCodeList);


    /**
     * 根据组织 Id 和手机号查询用户
     *
     * @param organizationIdList 组织 Id集合
     * @param phoneNumber        手机号
     * @param tenantId           租户ID
     * @param ownerIds           保护字段主体ID集合
     * @return User
     */
    User getUserByOrganizationIdsAndOwnerIds(List<Long> organizationIdList, String tenantId, List<Long> ownerIds);
}
