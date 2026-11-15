package com.github.sparkzxl.oauth.administration.authentication.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowExecution;

/**
 * <p>
 * 租户Flow执行步骤 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:29:50
 */
@Mapper
public interface TenantFlowExecutionMapper extends BaseMapper<TenantFlowExecution> {
}
