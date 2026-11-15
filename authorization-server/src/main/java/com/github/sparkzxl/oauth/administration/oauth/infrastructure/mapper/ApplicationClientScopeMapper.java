package com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientScope;

/**
 * <p>
 * 客户端Scope关联表 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Mapper
public interface ApplicationClientScopeMapper extends BaseMapper<ApplicationClientScope> {

    /**
     * 查询应用ID协议列表。
     *
     * @param appId 应用ID
     * @return 结果列表，无匹配记录时为空
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT cs.id, cs.tenant_id, cs.app_id, cs.scope_code, cs.auto_approve, cs.created_at, cs.created_by "
            + "FROM sys_application_client_scope cs "
            + "INNER JOIN sys_oauth_scope s ON s.scope_code = cs.scope_code "
            + "WHERE cs.app_id = #{appId} AND s.status = 1")
    List<ApplicationClientScope> listByAppIdForProtocol(@Param("appId") String appId);

}
