package com.github.sparkzxl.oauth.administration.principal.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.UserRoleRelation;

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

}
