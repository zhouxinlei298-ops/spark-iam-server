package com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationMfa;

/**
 * <p>
 * 应用多因素认证配置 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-04-26
 */
@Mapper
public interface ApplicationMfaMapper extends BaseMapper<ApplicationMfa> {

    /**
     * 获取MFA应用IDAndScene。
     *
     * @param appId 应用ID
     * @param scene scene参数
     * @return 处理结果
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT * FROM sys_application_mfa WHERE is_delete = 0 AND app_id = #{appId} AND scene = #{scene} LIMIT 1;")
    ApplicationMfa getMfaByAppIdAndScene(@Param("appId") String appId,
                                         @Param("scene") String scene);

    /**
     * 查询MFA列表（按应用ID）。
     *
     * @param appId 应用ID
     * @return 结果列表，无匹配记录时为空
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT * FROM sys_application_mfa WHERE is_delete = 0 AND app_id = #{appId};")
    List<ApplicationMfa> listMfaByAppId(@Param("appId") String appId);

}
