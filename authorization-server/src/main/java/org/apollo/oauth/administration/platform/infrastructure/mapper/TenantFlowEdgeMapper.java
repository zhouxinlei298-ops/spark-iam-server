package org.apollo.oauth.administration.platform.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apollo.oauth.administration.platform.infrastructure.entity.TenantFlowEdge;

/**
 * 租户流程连线Mapper 接口。
 *
 * @author zhouxinlei
 * @since 2026-08-04
 */
@Mapper
public interface TenantFlowEdgeMapper extends BaseMapper<TenantFlowEdge> {
}
