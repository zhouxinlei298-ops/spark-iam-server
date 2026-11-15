package com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialProviderConfig;

/**
 * <p>
 * 社交供应商配置 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-18 17:23:16
 */
@Mapper
public interface SocialProviderConfigMapper extends BaseMapper<SocialProviderConfig> {

    /**
     * 协议交互没有 Apollo 请求租户上下文；publicId 是跨租户唯一的可信查找键。
     *
     * @param publicId 公开ID
     * @return 处理结果
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT * FROM sys_social_provider_config WHERE public_id = #{publicId} AND status = 1 AND secret_state = 'READY' LIMIT 1")
    SocialProviderConfig findEnabledByPublicIdForProtocol(@Param("publicId") String publicId);

    /**
     * 租户来自已校验的应用策略快照，因此必须由 SQL 显式限定，而非依赖请求上下文。
     *
     * @param tenantId 租户ID
     * @return 结果列表，无匹配记录时为空
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT * FROM sys_social_provider_config WHERE tenant_id = #{tenantId} "
            + "AND status = 1 AND secret_state = 'READY' ORDER BY display_order ASC")
    List<SocialProviderConfig> listEnabledByTenantIdForProtocol(@Param("tenantId") String tenantId);
}
