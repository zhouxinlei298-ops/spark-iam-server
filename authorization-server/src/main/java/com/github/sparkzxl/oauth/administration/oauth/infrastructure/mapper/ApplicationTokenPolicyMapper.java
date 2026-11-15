package com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationTokenPolicy;

/**
 * <p>
 * 应用令牌TTL覆盖策略 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Mapper
public interface ApplicationTokenPolicyMapper extends BaseMapper<ApplicationTokenPolicy> {

}
