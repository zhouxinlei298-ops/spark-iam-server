package com.github.sparkzxl.oauth.administration.principal.domain.query;

import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.domain.model.*;

/**
 * principal 提供的同步 RBAC 关联读取；沿用原 SQL 过滤，企业缺失为 null，列表缺失为空，数据源异常直接传播。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
public interface RbacMembershipQuery {

    /**
     * 查询用户在指定组织下关联的第一个未删除企业。
     *
     * @param userId 用户 ID
     * @param organizationId 组织 ID
     * @return 企业只读投影；没有匹配的企业关系时返回 null
     */
    EnterpriseMembershipSnapshot getEnterpriseByUserId(Long userId, long organizationId);

    /**
     * 查询用户在指定组织下关联的未删除角色。
     *
     * @param userId 用户 ID
     * @param organizationId 组织 ID
     * @return 按数据源返回顺序构成的不可变角色投影列表；无匹配时返回空列表
     */
    List<RoleMembershipSnapshot> roleListByUserId(Long userId, long organizationId);

    /**
     * 查询用户在指定组织下关联的未删除岗位。
     *
     * @param userId 用户 ID
     * @param organizationId 组织 ID
     * @return 按数据源返回顺序构成的不可变岗位投影列表；无匹配时返回空列表
     */
    List<StationMembershipSnapshot> stationListByUserId(Long userId, long organizationId);
}
