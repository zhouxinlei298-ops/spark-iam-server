package com.github.sparkzxl.oauth.administration.authentication.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantSsoPolicy;

/**
 * <p>
 * 租户SSO策略 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:01:24
 */
@Mapper
public interface TenantSsoPolicyMapper extends BaseMapper<TenantSsoPolicy> {

    /**
     * 根据租户id查询租户SSO策略
     *
     * @param tenantId 租户Id
     * @return TenantSsoPolicy
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT * FROM tenant_sso_policy WHERE tenant_id = #{tenantId} LIMIT 1")
    TenantSsoPolicy selectByTenantId(@Param("tenantId") String tenantId);

}
