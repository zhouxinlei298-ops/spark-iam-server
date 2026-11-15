package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderExecutionPreparation;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderExecuteDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.WorkOrder;

/**
 * <p>
 * 工单 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-04-10
 */
public interface WorkOrderService {


    /**
     * 工单分页条件查询
     *
     * @param page          分页入参
     * @param workOrderDto 工单DTO分页查询对象
     * @return Page<WorkOrderVO>
     */
    Page<WorkOrderVO> page(Page<WorkOrder> page, WorkOrderDTO workOrderDto);


    /**
     * 工单集合条件查询
     *
     * @param workOrderDto 工单DTO查询对象
     * @return List<WorkOrderVO>
     */
    List<WorkOrderVO> list(WorkOrderDTO workOrderDto);


    /**
     * 根据id查询工单
     *
     * @param id id
     * @return WorkOrderVO
     */
    WorkOrderVO getById(Long id);

    /**
     * 新增工单
     *
     * @param workOrderSaveDto 工单新增DTO
     * @return boolean
     */
    boolean save(WorkOrderSaveDTO workOrderSaveDto);


    /**
     * 修改工单
     *
     * @param workOrderUpdateDto 工单修改DTO
     * @return boolean
     */
    boolean updateById(WorkOrderUpdateDTO workOrderUpdateDto);


    /**
     * 根据id删除工单
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

    /**
     * 执行前置准备：加载工单与数据源并完成全部廉价校验（存在性/状态/配置）。
     *
     * <p>供执行端点在敏感操作证据消费之前调用（051 方案 T3：可预期失败发生在消费前，
     * 不烧证据）；返回的准备结果必须原样传入 {@link #executePrepared}。</p>
     *
     * @param id 工单ID
     * @return 执行准备结果
     */
    WorkOrderExecutionPreparation prepareExecution(Long id);

    /**
     * 执行已通过前置准备的工单SQL（纯副作用：写轨迹、执行SQL、更新状态）。
     *
     * @param preparation {@link #prepareExecution} 返回的准备结果
     * @param executeDTO  执行请求DTO
     * @return boolean
     */
    boolean executePrepared(WorkOrderExecutionPreparation preparation, WorkOrderExecuteDTO executeDTO);

}
