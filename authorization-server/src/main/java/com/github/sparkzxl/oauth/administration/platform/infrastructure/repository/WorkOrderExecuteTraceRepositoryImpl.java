package com.github.sparkzxl.oauth.administration.platform.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.WorkOrderExecuteTraceRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.WorkOrderExecuteTrace;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.WorkOrderExecuteTraceMapper;
import org.springframework.stereotype.Repository;

/**
 * 工单SQL执行轨迹 仓储实现类
 *
 * @author zhouxinlei
 * @since 2025-05-07
 */
@Repository
public class WorkOrderExecuteTraceRepositoryImpl extends ServiceImpl<WorkOrderExecuteTraceMapper, WorkOrderExecuteTrace> implements WorkOrderExecuteTraceRepository {

}
