package com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApiResource;

/**
 * <p>
 * 服务端资源目录持久化 Mapper；管理 API 负责权限和 URI 规范化
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-16
 */
@Mapper
public interface ApiResourceMapper extends BaseMapper<ApiResource> {
}
