package com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper;

import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantBootstrapTemplate;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * <p>
 * 租户初始化模板：新租户聚合初始化契约的平台级数据化存储 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-11-22 13:29:14
 */
@Mapper
public interface TenantBootstrapTemplateMapper extends BaseMapper<TenantBootstrapTemplate> {

}
