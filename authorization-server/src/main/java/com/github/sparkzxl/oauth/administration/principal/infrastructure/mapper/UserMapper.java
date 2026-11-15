package com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.github.sparkzxl.mybatis.base.mapper.SuperMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.*;
import com.github.sparkzxl.oauth.administration.principal.domain.query.RbacDataCriteria;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantUser;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;

import java.util.List;

/**
 * <p>
 * 用户信息 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 * @see User
 * @see RbacDataCriteria
 */
@Mapper
public interface UserMapper extends SuperMapper<User> {

    /**
     * 按租户统计已占用 username 数量，包含逻辑删除记录以保持现有账号不可复用契约。
     * 这是保留名称检查，故有意使用独立 SQL，不套用普通用户查询的逻辑删除过滤。
     *
     * @param tenantId 租户 ID
     * @param username 登录账号
     * @return 数量
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT COUNT(*) FROM sys_users WHERE tenant_id = #{tenantId} AND username = #{username}")
    long countByTenantIdAndUsername(@Param("tenantId") String tenantId, @Param("username") String username);

    /**
     * 按主键读取用户，显式忽略租户行拦截。
     *
     * <p>主键全局唯一；调用方必须用当前租户上下文或上层身份快照校验租户一致性，
     * 用于刷新令牌等没有租户载体的恢复路径。</p>
     *
     * @param id 用户主键
     * @return 用户；不存在或已逻辑删除时为 null
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT * FROM sys_users WHERE id = #{id} AND is_delete = 0 LIMIT 1")
    User selectByIdIgnoreTenant(@Param("id") Long id);

    /**
     * RBAC结构化用户分页；SQL统一由UserMapper.xml维护。
     *
     * @param page          分页参数
     * @param queryWrapper  基础用户与保护字段条件
     * @param rbacDataQuery RBAC结构化条件
     * @param tenantId      已校验的当前租户ID
     * @return 用户分页
     */
    Page<User> selectRbacPage(Page<User> page,
                              @Param(Constants.WRAPPER) QueryWrapper<User> queryWrapper,
                              @Param("rbac") RbacDataCriteria rbacDataQuery,
                              @Param("tenantId") String tenantId);

}
