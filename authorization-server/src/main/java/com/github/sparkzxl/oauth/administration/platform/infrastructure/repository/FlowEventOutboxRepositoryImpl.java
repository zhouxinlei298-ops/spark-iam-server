package com.github.sparkzxl.oauth.administration.platform.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.FlowEventOutboxRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.FlowEventOutbox;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.FlowEventOutboxMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * Flow事件outbox 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 17:37:38
 */
@Repository
public class FlowEventOutboxRepositoryImpl extends ServiceImpl<FlowEventOutboxMapper, FlowEventOutbox> implements FlowEventOutboxRepository {

}
