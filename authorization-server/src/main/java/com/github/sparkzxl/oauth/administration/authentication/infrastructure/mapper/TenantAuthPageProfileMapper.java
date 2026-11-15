package com.github.sparkzxl.oauth.administration.authentication.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantAuthPageProfile;

/**
 * <p>
 * 租户认证页品牌配置 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-30 17:44:03
 */
@Mapper
public interface TenantAuthPageProfileMapper extends BaseMapper<TenantAuthPageProfile> {

    /**
     * 公开认证页没有 Apollo Tenant Context，必须按显式可信租户键查询。
     *
     * @param tenantId 租户 ID
     * @return 品牌配置
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT * FROM tenant_auth_page_profile WHERE tenant_id = #{tenantId}")
    TenantAuthPageProfile selectByTenantId(@Param("tenantId") String tenantId);
}
