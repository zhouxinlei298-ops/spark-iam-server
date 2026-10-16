package org.apollo.oauth.administration.application.infrastructure.mapper;

import java.util.List;
import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationResourceBinding;
import org.apollo.oauth.administration.application.infrastructure.entity.ProtocolResourceBindingRow;

/**
 * <p>
 * 应用资源绑定与目录的可信联合读取
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-16
 */
@Mapper
public interface ApplicationResourceBindingMapper extends BaseMapper<ApplicationResourceBinding> {
    /**
     * 读取全部绑定和目录状态；保留停用、孤儿和跨租户行供失败关闭校验。
     * @param appId 可信应用标识
     * @return 原始绑定行
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT b.tenant_id,b.resource_indicator,b.audience,CASE WHEN b.enabled IN(0,1) THEN b.enabled ELSE NULL END AS enabled,b.version, "
            + "r.tenant_id AS resource_tenant_id,r.resource_scope,(r.enabled=1) AS resource_enabled,r.version AS resource_version "
            + "FROM sys_application_resource_binding b LEFT JOIN sys_api_resource r "
            + "ON r.resource_indicator=b.resource_indicator WHERE b.app_id=#{appId} ORDER BY b.resource_indicator")
    List<ProtocolResourceBindingRow> findForProtocol(@Param("appId") String appId);
    /**
     * 删除已删除应用的绑定。
     * @param appId 可信应用标识
     * @param tenantId 应用所属租户
     * @return 删除行数
     */
    @InterceptorIgnore(tenantLine = "true")
    @Delete("DELETE FROM sys_application_resource_binding WHERE app_id=#{appId} AND tenant_id=#{tenantId}")
    int deleteForApplication(@Param("appId") String appId, @Param("tenantId") String tenantId);
}

