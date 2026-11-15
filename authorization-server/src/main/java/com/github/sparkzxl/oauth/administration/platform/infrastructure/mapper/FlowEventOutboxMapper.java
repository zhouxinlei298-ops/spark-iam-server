package com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.FlowEventOutbox;

/**
 * <p>
 * Flow事件outbox Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 17:37:38
 */
@Mapper
public interface FlowEventOutboxMapper extends BaseMapper<FlowEventOutbox> {
}
