package com.github.sparkzxl.oauth.administration.authentication.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowSelection;

/**
 * <p>
 * 租户Flow选择状态 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:29:50
 */
@Mapper
public interface TenantFlowSelectionMapper extends BaseMapper<TenantFlowSelection> {

}
