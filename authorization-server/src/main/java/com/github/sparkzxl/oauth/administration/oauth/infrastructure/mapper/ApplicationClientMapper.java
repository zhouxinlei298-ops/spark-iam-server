package com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClient;

/**
 * <p>
 * 应用客户端配置 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-04-26
 */
@Mapper
public interface ApplicationClientMapper extends BaseMapper<ApplicationClient> {

    /**
     * get（按应用ID）。
     *
     * @param appId 应用ID
     * @return 处理结果
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT * FROM sys_application_client WHERE is_delete = 0 AND app_id = #{appId} LIMIT 1")
    ApplicationClient getByAppId(@Param("appId") String appId);

    /**
     * 按应用标识更新客户端行的登录与退出回调地址。
     *
     * @param appId             应用标识
     * @param redirectUri       登录回调地址
     * @param logoutRedirectUri 退出回调地址
     * @param updatedAt         更新时间
     * @param updatedBy         更新人
     * @return 影响行数
     */
    @InterceptorIgnore(tenantLine = "true")
    @Update("UPDATE sys_application_client SET redirect_uri = #{redirectUri}, "
            + "logout_redirect_uri = #{logoutRedirectUri}, updated_at = #{updatedAt}, updated_by = #{updatedBy} "
            + "WHERE is_delete = 0 AND app_id = #{appId}")
    int updateRedirectUrisByAppId(@Param("appId") String appId, @Param("redirectUri") String redirectUri,
                                  @Param("logoutRedirectUri") String logoutRedirectUri,
                                  @Param("updatedAt") LocalDateTime updatedAt, @Param("updatedBy") Long updatedBy);

}
