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
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowDefinitionDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowDefinitionSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowDefinitionUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowDefinitionVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.PlatformFlowDefinitionService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 平台Flow定义 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:29:50
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/platform/platform-flow-definition")
@Api(tags = {"平台Flow定义管理"})
@RequiredArgsConstructor
public class PlatformFlowDefinitionController {

    private final PlatformFlowDefinitionService platformFlowDefinitionService;

    /**
     * 平台流程定义分页查询。
     *
     * @param current                   当前页
     * @param size                      每页数量
     * @param platformFlowDefinitionDto 平台流程定义请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "平台Flow定义分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "平台Flow定义分页查询")
    @PostMapping("/page")
    public Page<PlatformFlowDefinitionVO> platformFlowDefinitionPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                                     @RequestBody PlatformFlowDefinitionDTO platformFlowDefinitionDto) {
        return platformFlowDefinitionService.page(new Page<>(current, size), platformFlowDefinitionDto);
    }

    /**
     * 查询平台流程定义列表。
     *
     * @param platformFlowDefinitionDto 平台流程定义请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "平台Flow定义列表查询", httpMethod = "POST", response = PlatformFlowDefinitionVO.class)
    @HttpRequestLog(value = "平台Flow定义列表查询")
    @PostMapping("/list")
    public List<PlatformFlowDefinitionVO> platformFlowDefinitionList(@RequestBody PlatformFlowDefinitionDTO platformFlowDefinitionDto) {
        return platformFlowDefinitionService.list(platformFlowDefinitionDto);
    }

    /**
     * 获取平台流程定义（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "平台Flow定义详情查询", httpMethod = "GET", response = PlatformFlowDefinitionVO.class)
    @HttpRequestLog(value = "平台Flow定义详情查询")
    @GetMapping("/getById")
    public PlatformFlowDefinitionVO getPlatformFlowDefinitionById(@RequestParam(value = "id") Long id) {
        return platformFlowDefinitionService.getById(id);
    }

}
