package com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.UserRoleRelation;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Enterprise;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Role;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Station;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * <p>
 * 用户角色关联表 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-01-06 16:38:04
 */
@Mapper
public interface UserRoleRelationMapper extends BaseMapper<UserRoleRelation> {

    /**
     * 根据用户 Id 查询企业信息
     *
     * @param userId         用户 Id
     * @param organizationId 组织 Id
     * @return Enterprise
     */
    Enterprise getEnterpriseByUserId(@Param("userId") Long userId,
                                     @Param("organizationId") long organizationId);

    /**
     * 根据用户 Id 查询角色列表
     *
     * @param userId         用户 Id
     * @param organizationId 组织 Id
     * @return List<Role>
     */
    List<Role> roleListByUserId(@Param("userId") Long userId,
                                @Param("organizationId") long organizationId);

    /**
     * 根据用户 Id 查询岗位列表
     *
     * @param userId         用户 Id
     * @param organizationId 组织 Id
     * @return List<Station>
     */
    List<Station> stationListByUserId(@Param("userId") Long userId,
                                      @Param("organizationId") long organizationId);

    /**
     * 根据组织 Id 查询用户列表
     *
     * @param organizationIdList 组织 Id集合
     * @return List<User>
     */
    List<User> userListByOrganizationIdList(@Param("organizationIdList") List<Long> organizationIdList);

    /**
     * 根据统一社会信用代码列表查询企业用户列表
     *
     * @param socialCreditCodeList 统一社会信用代码列表
     * @return List<User>
     */
    List<User> userListBySocialCreditCodeList(@Param("socialCreditCodeList") List<String> socialCreditCodeList);


    /**
     * 根据组织集合、主体集合和租户查询用户
     *
     * @param organizationIdList 组织 Id集合
     * @param tenantId           租户ID
     * @param ownerIds           主体 ID 集合
     * @return 匹配的用户；未匹配时返回 {@code null}
     */
    User getUserByOrganizationIdsAndOwnerIds(@Param("organizationIdList") List<Long> organizationIdList,
                                            @Param("tenantId") String tenantId,
                                            @Param("ownerIds") List<Long> ownerIds);


}
