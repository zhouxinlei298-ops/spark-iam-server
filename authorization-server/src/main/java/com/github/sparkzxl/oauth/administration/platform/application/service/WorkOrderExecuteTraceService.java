package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderExecuteTraceVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.WorkOrderExecuteTrace;

/**
 * 工单SQL执行轨迹 服务接口
 *
 * @author zhouxinlei
 * @since 2025-05-07
 */
public interface WorkOrderExecuteTraceService {

    /**
     * 根据工单ID查询执行轨迹列表
     *
     * @param workOrderId 工单ID
     * @return List<WorkOrderExecuteTraceVO>
     */
    List<WorkOrderExecuteTraceVO> listByWorkOrderId(Long workOrderId);

}
