package com.github.sparkzxl.oauth.iam.telemetry.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.entity.IamObservabilityEvent;

/**
 * <p>
 * IAM统一可观测性事件 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-03 16:19:02
 */
@Mapper
public interface IamObservabilityEventMapper extends BaseMapper<IamObservabilityEvent> {

}
