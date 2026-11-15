package com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;

/**
 * <p>
 * 应用信息 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-05-05
 */
@Mapper
public interface ApplicationMapper extends BaseMapper<Application> {

    /**
     * 统计全局应用 ID 占用数量。
     *
     * @param appId 应用 ID
     * @return 匹配数量；已删除应用仍保留标识，显式忽略租户过滤
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT COUNT(*) FROM sys_application WHERE app_id = #{appId}")
    long countByAppIdGlobally(@Param("appId") String appId);

    /**
     * 查询（按应用ID）。
     *
     * @param appId 应用ID
     * @return 处理结果
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT id, app_id, app_secret, app_name, app_url, icon, app_type, describe_, " +
            "status, is_delete, created_by, created_at, updated_by, updated_at, tenant_id " +
            "FROM sys_application WHERE is_delete = 0 AND app_id =  #{appId}")
    Application selectByAppId(@Param("appId") String appId);

}
