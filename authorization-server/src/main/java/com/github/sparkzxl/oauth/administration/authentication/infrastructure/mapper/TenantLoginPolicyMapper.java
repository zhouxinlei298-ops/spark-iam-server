package com.github.sparkzxl.oauth.administration.authentication.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantLoginPolicy;

/**
 * <p>
 * 租户登录策略 Mapper
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-26 22:24:00
 */
@Mapper
public interface TenantLoginPolicyMapper extends BaseMapper<TenantLoginPolicy> {

    /**
     * 查询租户启用登录策略
     *
     * @param tenantId 租户 ID
     * @return 启用策略；不存在时返回 {@code null}
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT * FROM tenant_login_policy WHERE tenant_id = #{tenantId} AND status = 1")
    TenantLoginPolicy selectActiveByTenantId(@Param("tenantId") String tenantId);
}
