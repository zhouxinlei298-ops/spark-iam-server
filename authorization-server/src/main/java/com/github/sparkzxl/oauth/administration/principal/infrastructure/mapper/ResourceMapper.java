package com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Resource;

/**
 * <p>
 * 资源信息 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Mapper
public interface ResourceMapper extends BaseMapper<Resource> {

}
