package com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialProvider;

/**
 * <p>
 * 社交供应商 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-18 17:23:16
 */
@Mapper
public interface SocialProviderMapper extends BaseMapper<SocialProvider> {

    /**
     * 供应商目录是平台级数据，不包含 tenant_id，协议查询不得注入租户条件。
     *
     * @param id 主键ID
     * @return 处理结果
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT * FROM sys_social_provider WHERE id = #{id} AND status = 1")
    SocialProvider findEnabledByIdForProtocol(@Param("id") Long id);
}
