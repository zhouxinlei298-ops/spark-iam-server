package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.application.convert.WorkOrderExecuteTraceConvert;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderExecuteTraceVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.WorkOrderExecuteTraceService;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.WorkOrderExecuteTraceRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.WorkOrderExecuteTrace;
import org.springframework.stereotype.Service;

/**
 * 工单SQL执行轨迹 服务实现类
 *
 * @author zhouxinlei
 * @since 2025-05-07
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkOrderExecuteTraceServiceImpl implements WorkOrderExecuteTraceService {

    private final WorkOrderExecuteTraceRepository workOrderExecuteTraceRepository;

    /**
     * {@inheritDoc}
     */
    @Override
    public List<WorkOrderExecuteTraceVO> listByWorkOrderId(Long workOrderId) {
        LambdaQueryWrapper<WorkOrderExecuteTrace> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(WorkOrderExecuteTrace::getWorkOrderId, workOrderId);
        queryWrapper.orderByDesc(WorkOrderExecuteTrace::getCreatedAt);
        List<WorkOrderExecuteTrace> traceList = workOrderExecuteTraceRepository.list(queryWrapper);
        return WorkOrderExecuteTraceConvert.INSTANCE.convertVoList(traceList);
    }

}
