package com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.TenantEmailConfig;

/**
 * <p>
 * 租户邮件配置 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:01:24
 */
@Mapper
public interface TenantEmailConfigMapper extends BaseMapper<TenantEmailConfig> {

    /**
     * 查询启用（按租户ID）。
     *
     * @param tenantId 租户ID
     * @return 处理结果
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT * FROM tenant_email_config WHERE tenant_id = #{tenantId} AND enabled = 1")
    TenantEmailConfig selectEnabledByTenantId(@Param("tenantId") String tenantId);
}
