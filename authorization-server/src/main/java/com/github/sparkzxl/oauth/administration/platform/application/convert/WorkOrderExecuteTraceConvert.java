package com.github.sparkzxl.oauth.administration.platform.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderExecuteTraceVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.WorkOrderExecuteTrace;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * 工单SQL执行轨迹 转换类
 *
 * @author zhouxinlei
 * @since 2025-05-07
 */
@Mapper
public interface WorkOrderExecuteTraceConvert {

    WorkOrderExecuteTraceConvert INSTANCE = Mappers.getMapper(WorkOrderExecuteTraceConvert.class);

    /**
     * WorkOrderExecuteTrace转换为VO
     *
     * @param trace 轨迹实体
     * @return WorkOrderExecuteTraceVO
     */
    WorkOrderExecuteTraceVO convertVo(WorkOrderExecuteTrace trace);

    /**
     * 列表转换
     *
     * @param traceList 轨迹列表
     * @return List<WorkOrderExecuteTraceVO>
     */
    List<WorkOrderExecuteTraceVO> convertVoList(List<WorkOrderExecuteTrace> traceList);

    /**
     * 分页转换
     *
     * @param tracePage 轨迹分页
     * @return Page<WorkOrderExecuteTraceVO>
     */
    Page<WorkOrderExecuteTraceVO> convertVoPage(Page<WorkOrderExecuteTrace> tracePage);

}
