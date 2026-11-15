package com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationSecurityPolicy;

/**
 * <p>
 * 应用安全策略 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Mapper
public interface ApplicationSecurityPolicyMapper extends BaseMapper<ApplicationSecurityPolicy> {

    /**
     * 查询租户IDAnd应用ID。
     *
     * @param tenantId 租户ID
     * @param appId    应用ID
     * @return 处理结果
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT * FROM sys_application_security_policy WHERE tenant_id = #{tenantId} AND app_id = #{appId}")
    ApplicationSecurityPolicy selectByTenantIdAndAppId(@Param("tenantId") String tenantId,
                                                       @Param("appId") String appId);
}
