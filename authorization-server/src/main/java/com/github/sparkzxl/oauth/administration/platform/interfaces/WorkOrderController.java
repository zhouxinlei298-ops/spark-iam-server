package com.github.sparkzxl.oauth.administration.platform.interfaces;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiImplicitParams;
import io.swagger.annotations.ApiOperation;
import java.util.Collections;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderExecuteDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderExecutionPreparation;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderExecuteTraceVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.WorkOrderExecuteTraceService;
import com.github.sparkzxl.oauth.administration.platform.application.service.WorkOrderService;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket;
import com.github.sparkzxl.oauth.sharedkernel.security.AdminPermission;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuarded;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuardPort;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 工单 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-04-10
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/work-order")
@Api(tags = {"工单管理"})
@RequiredArgsConstructor
public class WorkOrderController {

    private final WorkOrderService workOrderService;
    private final WorkOrderExecuteTraceService workOrderExecuteTraceService;
    private final SensitiveOperationGuardPort sensitiveOperationGuard;

    /**
     * 工单排序分页查询。
     *
     * @param current      当前页
     * @param size         每页数量
     * @param workOrderDto 工单排序请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "工单分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "工单分页查询")
    @PostMapping("/page")
    public Page<WorkOrderVO> workOrderPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                           @RequestBody WorkOrderDTO workOrderDto) {
        return workOrderService.page(new Page<>(current, size), workOrderDto);
    }

    /**
     * 查询工单排序列表。
     *
     * @param workOrderDto 工单排序请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "工单列表查询", httpMethod = "POST", response = WorkOrderVO.class)
    @HttpRequestLog(value = "工单列表查询")
    @PostMapping("/list")
    public List<WorkOrderVO> workOrderList(@RequestBody WorkOrderDTO workOrderDto) {
        return workOrderService.list(workOrderDto);
    }

    /**
     * 获取工单排序（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "工单详情查询", httpMethod = "GET", response = WorkOrderVO.class)
    @HttpRequestLog(value = "工单详情查询")
    @GetMapping("/getById")
    public WorkOrderVO getWorkOrderById(@RequestParam(value = "id") Long id) {
        return workOrderService.getById(id);
    }

    /**
     * 保存工单排序。
     *
     * @param workOrderSaveDto 工单排序保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "工单新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "工单新增")
    @PostMapping("/save")
    public Boolean saveWorkOrder(@Validated @RequestBody WorkOrderSaveDTO workOrderSaveDto) {
        return workOrderService.save(workOrderSaveDto);
    }

    /**
     * 更新工单排序。
     *
     * @param workOrderUpdateDto 工单排序更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "工单修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "工单修改")
    @PostMapping("/update")
    public Boolean updateWorkOrder(@Validated @RequestBody WorkOrderUpdateDTO workOrderUpdateDto) {
        return workOrderService.updateById(workOrderUpdateDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "工单删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "工单删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return workOrderService.deleteById(id);
    }


    /**
     * 执行SQL（按主键）。
     *
     * <p>敏感操作步进守卫（051 方案 T3）：顺序固定为 廉价校验（prepareExecution）→
     * 证据原子消费（requireExecutionPermission）→ 纯副作用（executePrepared）；
     * 缺证据 / 已消费 / 参数被改一律 403，业务失败不退回证据。</p>
     *
     * @param executeDTO 执行请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "执行SQL", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "执行SQL")
    @PostMapping("/executeSQLById")
    @SensitiveOperationGuarded(SensitiveOperationGuardPort.SQL_WORK_ORDER_EXECUTE)
    @AdminPermission("platform:admin")
    public Boolean executeSQLById(@Validated @RequestBody WorkOrderExecuteDTO executeDTO) {
        WorkOrderExecutionPreparation preparation =
                workOrderService.prepareExecution(executeDTO.getId());
        SensitiveOperationExecutionTicket ticket =
                sensitiveOperationGuard.requireExecutionPermission(
                        SensitiveOperationGuardPort.SQL_WORK_ORDER_EXECUTE,
                        preparation.getWorkOrder().getOrderNo(),
                        Collections.singletonMap("id", String.valueOf(executeDTO.getId())));
        boolean succeeded;
        try {
            succeeded = workOrderService.executePrepared(preparation, executeDTO);
        } catch (RuntimeException exception) {
            sensitiveOperationGuard.reportExecution(ticket, false);
            throw exception;
        }
        sensitiveOperationGuard.reportExecution(ticket, succeeded);
        return succeeded;
    }

    /**
     * 查询工单排序ID列表。
     *
     * @param workOrderId 工单排序ID
     * @return 处理结果
     */
    @ApiOperation(value = "根据工单ID查询执行轨迹", httpMethod = "GET", response = WorkOrderExecuteTraceVO.class)
    @HttpRequestLog(value = "根据工单ID查询执行轨迹")
    @GetMapping("/execute-trace/listByWorkOrderId")
    public java.util.List<WorkOrderExecuteTraceVO> listByWorkOrderId(@RequestParam(value = "workOrderId") Long workOrderId) {
        return workOrderExecuteTraceService.listByWorkOrderId(workOrderId);
    }

}
