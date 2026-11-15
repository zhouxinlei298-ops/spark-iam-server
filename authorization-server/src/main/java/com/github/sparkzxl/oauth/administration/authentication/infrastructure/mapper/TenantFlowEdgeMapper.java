package com.github.sparkzxl.oauth.administration.authentication.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowEdge;

/**
 * 租户流程连线Mapper 接口。
 *
 * @author zhouxinlei
 * @since 2026-08-04
 */
@Mapper
public interface TenantFlowEdgeMapper extends BaseMapper<TenantFlowEdge> {
}
