package org.apollo.oauth.administration.identity.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.github.sparkzxl.mybatis.base.mapper.SuperMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apollo.oauth.administration.identity.infrastructure.entity.User;
import org.apollo.oauth.administration.organization.infrastructure.entity.TenantUser;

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
     * 根据租户id列表统计用户数量
     *
     * @param tenantIdList 租户id列表
     * @return List<TenantUser>
     */
    @InterceptorIgnore(tenantLine = "true")
    List<TenantUser> countByTenantIdList(@Param("tenantIdList") List<String> tenantIdList);

    /**
     * 查询租户IDAnd用户名。
     *
     * @param tenantId 租户ID
     * @param username 用户名参数
     * @return 处理结果
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT * FROM sys_users WHERE tenant_id = #{tenantId} AND username = #{username} AND status = 1 AND is_delete = 0")
    User selectByTenantIdAndUsername(@Param("tenantId") String tenantId, @Param("username") String username);

    /**
     * 按租户统计 username 数量。
     *
     * @param tenantId 租户 ID
     * @param username 登录账号
     * @return 数量
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT COUNT(*) FROM sys_users WHERE tenant_id = #{tenantId} AND username = #{username}")
    long countByTenantIdAndUsername(@Param("tenantId") String tenantId, @Param("username") String username);

}
