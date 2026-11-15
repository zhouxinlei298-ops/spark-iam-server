package com.github.sparkzxl.oauth.administration.platform.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.WorkOrder;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 工单 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-04-10
 */
@Mapper
public interface WorkOrderConvert {

    WorkOrderConvert INSTANCE = Mappers.getMapper(WorkOrderConvert.class);

    /**
     * workOrderDto转换为WorkOrder
     *
     * @param workOrderDto 工单DTO对象
     * @return WorkOrder
     */
    WorkOrder convertWorkOrder(WorkOrderDTO workOrderDto);

    /**
     * workOrderSaveDto转换为WorkOrder
     *
     * @param workOrderSaveDto 工单保存对象
     * @return WorkOrder
     */
    WorkOrder convertWorkOrder(WorkOrderSaveDTO workOrderSaveDto);

    /**
     * workOrderUpdateDto转换为WorkOrder
     *
     * @param workOrderUpdateDto 工单更新对象
     * @return WorkOrder
     */
    WorkOrder convertWorkOrder(WorkOrderUpdateDTO workOrderUpdateDto);

    /**
     * WorkOrder转换为WorkOrderVO
     *
     * @param workOrder 工单DTO对象
     * @return WorkOrderVO
     */
    WorkOrderVO convertWorkOrderVo(WorkOrder workOrder);

    /**
     * workOrder列表转换为WorkOrderVO列表
     *
     * @param workOrderList 工单列表
     * @return List<WorkOrderVO>
     */
    List<WorkOrderVO> convertWorkOrderVoList(List<WorkOrder> workOrderList);

    /**
     * 工单分页对象转换为WorkOrderVO分页对象
     *
     * @param workOrderPage 工单分页对象
     * @return Page<WorkOrderVO>
     */
    Page<WorkOrderVO> convertWorkOrderVoPage(Page<WorkOrder> workOrderPage);
}
