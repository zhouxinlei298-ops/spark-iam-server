package com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientPolicy;

/**
 * <p>
 * 应用客户端策略配置 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Mapper
public interface ApplicationClientPolicyMapper extends BaseMapper<ApplicationClientPolicy> {

    /**
     * 获取应用ID协议。
     *
     * @param appId 应用ID
     * @return 处理结果
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT id, tenant_id, app_id, id_token_signed_response_alg, token_endpoint_auth_signing_alg, "
            + "token_endpoint_auth_method, subject_type, sector_identifier_uri, jwks_uri, jwks, require_auth_time, "
            + "default_max_age_seconds, default_acr_values, minimum_acr_value, acr_loa_map "
            + "FROM sys_application_client_policy "
            + "WHERE app_id = #{appId} LIMIT 1")
    ApplicationClientPolicy getByAppIdForProtocol(@Param("appId") String appId);
}
