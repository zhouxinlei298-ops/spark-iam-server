package com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OperateLog;

/**
 * <p>
 * 系统日志 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Mapper
public interface OperateLogMapper extends BaseMapper<OperateLog> {

}
