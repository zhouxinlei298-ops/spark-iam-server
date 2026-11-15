package com.github.sparkzxl.oauth.administration.authentication.interfaces;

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
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowExecutionDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowExecutionSaveDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowExecutionUpdateDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowExecutionVO;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantFlowExecutionService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 租户Flow执行步骤 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:29:50
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/platform/tenant-flow-execution")
@Api(tags = {"租户Flow执行步骤管理"})
@RequiredArgsConstructor
public class TenantFlowExecutionController {

    private final TenantFlowExecutionService tenantFlowExecutionService;

    /**
     * 租户流程执行分页查询。
     *
     * @param current                当前页
     * @param size                   每页数量
     * @param tenantFlowExecutionDto 租户流程执行请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "租户Flow执行步骤分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "租户Flow执行步骤分页查询")
    @PostMapping("/page")
    public Page<TenantFlowExecutionVO> tenantFlowExecutionPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                               @RequestBody TenantFlowExecutionDTO tenantFlowExecutionDto) {
        return tenantFlowExecutionService.page(new Page<>(current, size), tenantFlowExecutionDto);
    }

    /**
     * 查询租户流程执行列表。
     *
     * @param tenantFlowExecutionDto 租户流程执行请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "租户Flow执行步骤列表查询", httpMethod = "POST", response = TenantFlowExecutionVO.class)
    @HttpRequestLog(value = "租户Flow执行步骤列表查询")
    @PostMapping("/list")
    public List<TenantFlowExecutionVO> tenantFlowExecutionList(@RequestBody TenantFlowExecutionDTO tenantFlowExecutionDto) {
        return tenantFlowExecutionService.list(tenantFlowExecutionDto);
    }

    /**
     * 获取租户流程执行（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "租户Flow执行步骤详情查询", httpMethod = "GET", response = TenantFlowExecutionVO.class)
    @HttpRequestLog(value = "租户Flow执行步骤详情查询")
    @GetMapping("/getById")
    public TenantFlowExecutionVO getTenantFlowExecutionById(@RequestParam(value = "id") Long id) {
        return tenantFlowExecutionService.getById(id);
    }

}
