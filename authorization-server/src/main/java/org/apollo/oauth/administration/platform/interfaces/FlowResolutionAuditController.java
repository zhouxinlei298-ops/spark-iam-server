package org.apollo.oauth.administration.platform.interfaces;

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
import org.apollo.oauth.administration.platform.application.model.FlowResolutionAuditDTO;
import org.apollo.oauth.administration.platform.application.model.FlowResolutionAuditSaveDTO;
import org.apollo.oauth.administration.platform.application.model.FlowResolutionAuditUpdateDTO;
import org.apollo.oauth.administration.platform.application.model.FlowResolutionAuditVO;
import org.apollo.oauth.administration.platform.application.service.FlowResolutionAuditService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * Flow解析审计 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 17:37:38
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/platform/flow-resolution-audit")
@Api(tags = {"Flow解析审计管理"})
@RequiredArgsConstructor
public class FlowResolutionAuditController {

    private final FlowResolutionAuditService flowResolutionAuditService;

    /**
     * 流程解析审计分页查询。
     *
     * @param current                当前页
     * @param size                   每页数量
     * @param flowResolutionAuditDto 流程解析审计请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "Flow解析审计分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "Flow解析审计分页查询")
    @PostMapping("/page")
    public Page<FlowResolutionAuditVO> flowResolutionAuditPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                               @RequestBody FlowResolutionAuditDTO flowResolutionAuditDto) {
        return flowResolutionAuditService.page(new Page<>(current, size), flowResolutionAuditDto);
    }

    /**
     * 查询流程解析审计列表。
     *
     * @param flowResolutionAuditDto 流程解析审计请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "Flow解析审计列表查询", httpMethod = "POST", response = FlowResolutionAuditVO.class)
    @HttpRequestLog(value = "Flow解析审计列表查询")
    @PostMapping("/list")
    public List<FlowResolutionAuditVO> flowResolutionAuditList(@RequestBody FlowResolutionAuditDTO flowResolutionAuditDto) {
        return flowResolutionAuditService.list(flowResolutionAuditDto);
    }

    /**
     * 获取流程解析审计（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "Flow解析审计详情查询", httpMethod = "GET", response = FlowResolutionAuditVO.class)
    @HttpRequestLog(value = "Flow解析审计详情查询")
    @GetMapping("/getById")
    public FlowResolutionAuditVO getFlowResolutionAuditById(@RequestParam(value = "id") Long id) {
        return flowResolutionAuditService.getById(id);
    }

    /**
     * 保存流程解析审计。
     *
     * @param flowResolutionAuditSaveDto 流程解析审计保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "Flow解析审计新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "Flow解析审计新增")
    @PostMapping("/save")
    public Boolean saveFlowResolutionAudit(@Validated @RequestBody FlowResolutionAuditSaveDTO flowResolutionAuditSaveDto) {
        return flowResolutionAuditService.save(flowResolutionAuditSaveDto);
    }

    /**
     * 更新流程解析审计。
     *
     * @param flowResolutionAuditUpdateDto 流程解析审计更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "Flow解析审计修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "Flow解析审计修改")
    @PostMapping("/update")
    public Boolean updateFlowResolutionAudit(@Validated @RequestBody FlowResolutionAuditUpdateDTO flowResolutionAuditUpdateDto) {
        return flowResolutionAuditService.updateById(flowResolutionAuditUpdateDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "Flow解析审计删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "Flow解析审计删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return flowResolutionAuditService.deleteById(id);
    }
}
