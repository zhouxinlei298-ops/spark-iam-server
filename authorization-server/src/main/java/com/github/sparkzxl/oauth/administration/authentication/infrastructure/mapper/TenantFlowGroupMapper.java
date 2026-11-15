package com.github.sparkzxl.oauth.administration.authentication.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowGroup;

/**
 * <p>
 * 租户Flow组定义 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-09-13
 */
@Mapper
public interface TenantFlowGroupMapper extends BaseMapper<TenantFlowGroup> {

}
