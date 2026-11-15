package com.github.sparkzxl.oauth.administration.authentication.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantAuthPageAsset;

/**
 * <p>
 * 租户认证页受控资产 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-30 19:47:47
 */
@Mapper
public interface TenantAuthPageAssetMapper extends BaseMapper<TenantAuthPageAsset> {

}
