package com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RoleAuthority;

/**
 * <p>
 * 角色资源 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Mapper
public interface RoleAuthorityMapper extends BaseMapper<RoleAuthority> {

    /**
     * 根据角色ID集合和应用ID查询角色权限列表
     *
     * @param roleIdList 角色ID集合
     * @param appId      应用ID
     * @return List<RoleAuthority>
     */
    List<RoleAuthority> listByRoleIdListAndAppId(@Param("roleIdList") List<Long> roleIdList,
                                                 @Param("appId") String appId);
}
