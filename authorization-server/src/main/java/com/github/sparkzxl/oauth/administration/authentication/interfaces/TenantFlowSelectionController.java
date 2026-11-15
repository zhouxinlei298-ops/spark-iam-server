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
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowSelectionDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowSelectionSaveDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowSelectionUpdateDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowSelectionVO;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantFlowSelectionService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 租户Flow选择状态 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:29:50
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/platform/tenant-flow-selection")
@Api(tags = {"租户Flow选择状态管理"})
@RequiredArgsConstructor
public class TenantFlowSelectionController {

    private final TenantFlowSelectionService tenantFlowSelectionService;

    /**
     * 租户流程选择分页查询。
     *
     * @param current                当前页
     * @param size                   每页数量
     * @param tenantFlowSelectionDto 租户流程选择请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "租户Flow选择状态分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "租户Flow选择状态分页查询")
    @PostMapping("/page")
    public Page<TenantFlowSelectionVO> tenantFlowSelectionPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                               @RequestBody TenantFlowSelectionDTO tenantFlowSelectionDto) {
        return tenantFlowSelectionService.page(new Page<>(current, size), tenantFlowSelectionDto);
    }

    /**
     * 查询租户流程选择列表。
     *
     * @param tenantFlowSelectionDto 租户流程选择请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "租户Flow选择状态列表查询", httpMethod = "POST", response = TenantFlowSelectionVO.class)
    @HttpRequestLog(value = "租户Flow选择状态列表查询")
    @PostMapping("/list")
    public List<TenantFlowSelectionVO> tenantFlowSelectionList(@RequestBody TenantFlowSelectionDTO tenantFlowSelectionDto) {
        return tenantFlowSelectionService.list(tenantFlowSelectionDto);
    }

    /**
     * 获取租户流程选择（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "租户Flow选择状态详情查询", httpMethod = "GET", response = TenantFlowSelectionVO.class)
    @HttpRequestLog(value = "租户Flow选择状态详情查询")
    @GetMapping("/getById")
    public TenantFlowSelectionVO getTenantFlowSelectionById(@RequestParam(value = "id") Long id) {
        return tenantFlowSelectionService.getById(id);
    }

}
