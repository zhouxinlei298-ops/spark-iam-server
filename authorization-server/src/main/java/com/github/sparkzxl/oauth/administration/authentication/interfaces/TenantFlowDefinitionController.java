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
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowDefinitionDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowDefinitionSaveDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowDefinitionUpdateDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowDefinitionVO;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantFlowDefinitionService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 租户Flow定义 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:29:50
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/platform/tenant-flow-definition")
@Api(tags = {"租户Flow定义管理"})
@RequiredArgsConstructor
public class TenantFlowDefinitionController {

    private final TenantFlowDefinitionService tenantFlowDefinitionService;

    /**
     * 租户流程定义分页查询。
     *
     * @param current                 当前页
     * @param size                    每页数量
     * @param tenantFlowDefinitionDto 租户流程定义请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "租户Flow定义分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "租户Flow定义分页查询")
    @PostMapping("/page")
    public Page<TenantFlowDefinitionVO> tenantFlowDefinitionPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                                 @RequestBody TenantFlowDefinitionDTO tenantFlowDefinitionDto) {
        return tenantFlowDefinitionService.page(new Page<>(current, size), tenantFlowDefinitionDto);
    }

    /**
     * 查询租户流程定义列表。
     *
     * @param tenantFlowDefinitionDto 租户流程定义请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "租户Flow定义列表查询", httpMethod = "POST", response = TenantFlowDefinitionVO.class)
    @HttpRequestLog(value = "租户Flow定义列表查询")
    @PostMapping("/list")
    public List<TenantFlowDefinitionVO> tenantFlowDefinitionList(@RequestBody TenantFlowDefinitionDTO tenantFlowDefinitionDto) {
        return tenantFlowDefinitionService.list(tenantFlowDefinitionDto);
    }

    /**
     * 获取租户流程定义（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "租户Flow定义详情查询", httpMethod = "GET", response = TenantFlowDefinitionVO.class)
    @HttpRequestLog(value = "租户Flow定义详情查询")
    @GetMapping("/getById")
    public TenantFlowDefinitionVO getTenantFlowDefinitionById(@RequestParam(value = "id") Long id) {
        return tenantFlowDefinitionService.getById(id);
    }

}
