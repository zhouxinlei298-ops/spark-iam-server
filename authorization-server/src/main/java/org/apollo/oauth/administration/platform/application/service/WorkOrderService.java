package org.apollo.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import org.apollo.oauth.administration.platform.application.model.WorkOrderDTO;
import org.apollo.oauth.administration.platform.application.model.WorkOrderExecuteDTO;
import org.apollo.oauth.administration.platform.application.model.WorkOrderSaveDTO;
import org.apollo.oauth.administration.platform.application.model.WorkOrderUpdateDTO;
import org.apollo.oauth.administration.platform.application.model.WorkOrderVO;
import org.apollo.oauth.administration.platform.infrastructure.entity.WorkOrder;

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
     * @param workOrderDto: 工单DTO分页查询对象
     * @return Page<WorkOrderVO>
     */
    Page<WorkOrderVO> page(Page<WorkOrder> page, WorkOrderDTO workOrderDto);


    /**
     * 工单集合条件查询
     *
     * @param workOrderDto: 工单DTO查询对象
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
     * 执行工单SQL
     *
     * @param executeDTO 执行请求DTO（含工单ID、执行人信息、验证码）
     * @return boolean
     */
    boolean executeSQLById(WorkOrderExecuteDTO executeDTO);

}
