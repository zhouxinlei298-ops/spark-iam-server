package com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.TenantInteractionFrontend;

/**
 * 租户交互页前端绑定 Mapper。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-10
 */
@Mapper
public interface TenantInteractionFrontendMapper extends BaseMapper<TenantInteractionFrontend> {

    /**
     * 按租户查询绑定行。
     *
     * @param tenantId 租户 ID
     * @return 绑定行；不存在为空
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT * FROM tenant_interaction_frontend WHERE tenant_id = #{tenantId}")
    TenantInteractionFrontend selectByTenantId(@Param("tenantId") String tenantId);
}
