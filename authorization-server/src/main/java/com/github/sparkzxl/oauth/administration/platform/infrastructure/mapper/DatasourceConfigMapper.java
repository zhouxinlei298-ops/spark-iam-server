package com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.DatasourceConfig;

/**
 * <p>
 * 数据源配置 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-04-10
 */
@Mapper
public interface DatasourceConfigMapper extends BaseMapper<DatasourceConfig> {

}
