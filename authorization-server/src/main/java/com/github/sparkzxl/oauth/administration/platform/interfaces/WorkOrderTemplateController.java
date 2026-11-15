package com.github.sparkzxl.oauth.administration.platform.interfaces;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiImplicitParams;
import io.swagger.annotations.ApiOperation;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderTemplateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderTemplateSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderTemplateUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderTemplateVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.WorkOrderTemplateService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.Collections;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuardPort;
import com.github.sparkzxl.oauth.sharedkernel.security.AdminPermission;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuarded;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket;

/**
 * <p>
 * 工单模板 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-05-29
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/work-order-template")
@Api(tags = {"工单模板管理"})
@RequiredArgsConstructor
public class WorkOrderTemplateController {

    private final WorkOrderTemplateService workOrderTemplateService;
    private final SensitiveOperationGuardPort sensitiveOperationGuard;

    /**
     * 工单排序模板分页查询。
     *
     * @param current              当前页
     * @param size                 每页数量
     * @param workOrderTemplateDto 工单排序模板请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "工单模板分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "工单模板分页查询")
    @PostMapping("/page")
    public Page<WorkOrderTemplateVO> workOrderTemplatePage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                           @RequestBody WorkOrderTemplateDTO workOrderTemplateDto) {
        return workOrderTemplateService.page(new Page<>(current, size), workOrderTemplateDto);
    }

    /**
     * 查询工单排序模板列表。
     *
     * @param workOrderTemplateDto 工单排序模板请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "工单模板列表查询", httpMethod = "POST", response = WorkOrderTemplateVO.class)
    @HttpRequestLog(value = "工单模板列表查询")
    @PostMapping("/list")
    public List<WorkOrderTemplateVO> workOrderTemplateList(@RequestBody WorkOrderTemplateDTO workOrderTemplateDto) {
        return workOrderTemplateService.list(workOrderTemplateDto);
    }

    /**
     * 获取工单排序模板（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "工单模板详情查询", httpMethod = "GET", response = WorkOrderTemplateVO.class)
    @HttpRequestLog(value = "工单模板详情查询")
    @GetMapping("/getById")
    public WorkOrderTemplateVO getWorkOrderTemplateById(@RequestParam(value = "id") Long id) {
        return workOrderTemplateService.getById(id);
    }

    /**
     * 保存工单排序模板。
     *
     * @param workOrderTemplateSaveDto 工单排序模板保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "工单模板新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "工单模板新增")
    @PostMapping("/save")
    @SensitiveOperationGuarded(SensitiveOperationGuardPort.WORK_ORDER_TEMPLATE_WRITE)
    @AdminPermission("platform:admin")
    public Boolean saveWorkOrderTemplate(@Validated @RequestBody WorkOrderTemplateSaveDTO workOrderTemplateSaveDto) {
        // A-05：模板为全局面，写入走 step-up；证据按 code 绑定
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.WORK_ORDER_TEMPLATE_WRITE, workOrderTemplateSaveDto.getCode(),
                Collections.singletonMap("code", workOrderTemplateSaveDto.getCode()));
        Boolean result;
        try {
            result = workOrderTemplateService.save(workOrderTemplateSaveDto);
        } catch (RuntimeException exception) {
            sensitiveOperationGuard.reportExecution(ticket, false);
            throw exception;
        }
        sensitiveOperationGuard.reportExecution(ticket, Boolean.TRUE.equals(result));
        return result;
    }

    /**
     * 更新工单排序模板。
     *
     * @param workOrderTemplateUpdateDto 工单排序模板更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "工单模板修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "工单模板修改")
    @PostMapping("/update")
    @SensitiveOperationGuarded(SensitiveOperationGuardPort.WORK_ORDER_TEMPLATE_WRITE)
    @AdminPermission("platform:admin")
    public Boolean updateWorkOrderTemplate(@Validated @RequestBody WorkOrderTemplateUpdateDTO workOrderTemplateUpdateDto) {
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.WORK_ORDER_TEMPLATE_WRITE, workOrderTemplateUpdateDto.getCode(),
                Collections.singletonMap("code", workOrderTemplateUpdateDto.getCode()));
        Boolean result;
        try {
            result = workOrderTemplateService.updateById(workOrderTemplateUpdateDto);
        } catch (RuntimeException exception) {
            sensitiveOperationGuard.reportExecution(ticket, false);
            throw exception;
        }
        sensitiveOperationGuard.reportExecution(ticket, Boolean.TRUE.equals(result));
        return result;
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "工单模板删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "工单模板删除")
    @DeleteMapping("/delete")
    @SensitiveOperationGuarded(SensitiveOperationGuardPort.WORK_ORDER_TEMPLATE_WRITE)
    @AdminPermission("platform:admin")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.WORK_ORDER_TEMPLATE_WRITE, String.valueOf(id),
                Collections.singletonMap("code", String.valueOf(id)));
        Boolean result;
        try {
            result = workOrderTemplateService.deleteById(id);
        } catch (RuntimeException exception) {
            sensitiveOperationGuard.reportExecution(ticket, false);
            throw exception;
        }
        sensitiveOperationGuard.reportExecution(ticket, Boolean.TRUE.equals(result));
        return result;
    }

    /**
     * Excel导入
     *
     * @param multipartFile 文件
     * @return Integer
     */
    @ApiOperation(value = "Excel导入", httpMethod = "POST", response = Integer.class)
    @PostMapping("/import")
    public Integer importData(@RequestParam("file") MultipartFile multipartFile) {
        return workOrderTemplateService.importExcel(multipartFile);
    }

    /**
     * Excel导出
     *
     * @param workOrderTemplateDto 工单模板导出DTO
     * @param response             响应参数
     */
    @ApiOperation(value = "Excel导出", httpMethod = "POST", response = Integer.class)
    @RequestMapping(value = "/export", method = RequestMethod.POST, produces = "application/octet-stream")
    public void exportData(@RequestBody WorkOrderTemplateDTO workOrderTemplateDto, HttpServletResponse response) {
        workOrderTemplateService.exportData(workOrderTemplateDto, response);
    }

}
