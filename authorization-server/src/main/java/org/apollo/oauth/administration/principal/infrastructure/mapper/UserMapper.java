package org.apollo.oauth.administration.principal.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.github.sparkzxl.mybatis.base.mapper.SuperMapper;
import org.apache.ibatis.annotations.*;
import org.apollo.oauth.administration.principal.infrastructure.entity.TenantUser;
import org.apollo.oauth.administration.principal.infrastructure.entity.User;

import java.util.List;

/**
 * <p>
 * 用户信息 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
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

}
