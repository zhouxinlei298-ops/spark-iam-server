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
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowExecutionDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowExecutionSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowExecutionUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowExecutionVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.PlatformFlowExecutionService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 平台Flow执行步骤 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:29:50
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/platform/platform-flow-execution")
@Api(tags = {"平台Flow执行步骤管理"})
@RequiredArgsConstructor
public class PlatformFlowExecutionController {

    private final PlatformFlowExecutionService platformFlowExecutionService;

    /**
     * 平台流程执行分页查询。
     *
     * @param current                  当前页
     * @param size                     每页数量
     * @param platformFlowExecutionDto 平台流程执行请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "平台Flow执行步骤分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "平台Flow执行步骤分页查询")
    @PostMapping("/page")
    public Page<PlatformFlowExecutionVO> platformFlowExecutionPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                                   @RequestBody PlatformFlowExecutionDTO platformFlowExecutionDto) {
        return platformFlowExecutionService.page(new Page<>(current, size), platformFlowExecutionDto);
    }

    /**
     * 查询平台流程执行列表。
     *
     * @param platformFlowExecutionDto 平台流程执行请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "平台Flow执行步骤列表查询", httpMethod = "POST", response = PlatformFlowExecutionVO.class)
    @HttpRequestLog(value = "平台Flow执行步骤列表查询")
    @PostMapping("/list")
    public List<PlatformFlowExecutionVO> platformFlowExecutionList(@RequestBody PlatformFlowExecutionDTO platformFlowExecutionDto) {
        return platformFlowExecutionService.list(platformFlowExecutionDto);
    }

    /**
     * 获取平台流程执行（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "平台Flow执行步骤详情查询", httpMethod = "GET", response = PlatformFlowExecutionVO.class)
    @HttpRequestLog(value = "平台Flow执行步骤详情查询")
    @GetMapping("/getById")
    public PlatformFlowExecutionVO getPlatformFlowExecutionById(@RequestParam(value = "id") Long id) {
        return platformFlowExecutionService.getById(id);
    }

}
