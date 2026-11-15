package com.github.sparkzxl.oauth.administration.platform.interfaces;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiImplicitParams;
import io.swagger.annotations.ApiOperation;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderTemplateFieldDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderTemplateFieldSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderTemplateFieldUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderTemplateFieldVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.WorkOrderTemplateFieldService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 工单模板 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-01-10 14:48:20
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/work-order-template-field")
@Api(tags = {"工单模板管理"})
@RequiredArgsConstructor
public class WorkOrderTemplateFieldController {

    private final WorkOrderTemplateFieldService workOrderTemplateFieldService;

    /**
     * 工单排序模板字段分页查询。
     *
     * @param current                   当前页
     * @param size                      每页数量
     * @param workOrderTemplateFieldDto 工单排序模板字段请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "工单模板分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "工单模板分页查询")
    @PostMapping("/page")
    public Page<WorkOrderTemplateFieldVO> workOrderTemplateFieldPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                                     @RequestBody WorkOrderTemplateFieldDTO workOrderTemplateFieldDto) {
        return workOrderTemplateFieldService.page(new Page<>(current, size), workOrderTemplateFieldDto);
    }

    /**
     * 查询工单排序模板字段列表。
     *
     * @param workOrderTemplateFieldDto 工单排序模板字段请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "工单模板列表查询", httpMethod = "POST", response = WorkOrderTemplateFieldVO.class)
    @HttpRequestLog(value = "工单模板列表查询")
    @PostMapping("/list")
    public List<WorkOrderTemplateFieldVO> workOrderTemplateFieldList(@RequestBody WorkOrderTemplateFieldDTO workOrderTemplateFieldDto) {
        return workOrderTemplateFieldService.list(workOrderTemplateFieldDto);
    }

    /**
     * 获取工单排序模板字段（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "工单模板详情查询", httpMethod = "GET", response = WorkOrderTemplateFieldVO.class)
    @HttpRequestLog(value = "工单模板详情查询")
    @GetMapping("/getById")
    public WorkOrderTemplateFieldVO getWorkOrderTemplateFieldById(@RequestParam(value = "id") Long id) {
        return workOrderTemplateFieldService.getById(id);
    }

    /**
     * 保存工单排序模板字段。
     *
     * @param workOrderTemplateFieldSaveDto 工单排序模板字段保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "工单模板新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "工单模板新增")
    @PostMapping("/save")
    public Boolean saveWorkOrderTemplateField(@Validated @RequestBody WorkOrderTemplateFieldSaveDTO workOrderTemplateFieldSaveDto) {
        return workOrderTemplateFieldService.save(workOrderTemplateFieldSaveDto);
    }

    /**
     * 更新工单排序模板字段。
     *
     * @param workOrderTemplateFieldUpdateDto 工单排序模板字段更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "工单模板修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "工单模板修改")
    @PostMapping("/update")
    public Boolean updateWorkOrderTemplateField(@Validated @RequestBody WorkOrderTemplateFieldUpdateDTO workOrderTemplateFieldUpdateDto) {
        return workOrderTemplateFieldService.updateById(workOrderTemplateFieldUpdateDto);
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
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return workOrderTemplateFieldService.deleteById(id);
    }

}
