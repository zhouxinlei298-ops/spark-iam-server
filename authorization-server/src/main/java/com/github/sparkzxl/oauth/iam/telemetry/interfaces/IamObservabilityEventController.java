package com.github.sparkzxl.oauth.iam.telemetry.interfaces;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiImplicitParams;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.iam.telemetry.application.model.IamObservabilityEventDTO;
import com.github.sparkzxl.oauth.iam.telemetry.application.model.IamObservabilityEventVO;
import com.github.sparkzxl.oauth.iam.telemetry.application.service.IamObservabilityEventService;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * IAM统一可观测性事件只读查询控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-03 16:19:02
 */
@ResponseResult
@RestController
@RequestMapping("/admin/observability/iam-observability-event")
@Api(tags = {"IAM统一可观测性事件查询"})
@RequiredArgsConstructor
public class IamObservabilityEventController {

    private static final int MAX_PAGE_SIZE = 100;

    private final IamObservabilityEventService iamObservabilityEventService;

    /**
     * iamObservability事件分页查询。
     *
     * @param current                  当前页
     * @param size                     每页数量
     * @param iamObservabilityEventDto iamObservability事件请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "IAM统一可观测性事件分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "IAM统一可观测性事件分页查询")
    @PostMapping("/page")
    public Page<IamObservabilityEventVO> iamObservabilityEventPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                                   @RequestBody IamObservabilityEventDTO iamObservabilityEventDto) {
        if (current == null || current < 1 || size == null || size < 1
                || size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("invalid audit event page request");
        }
        return iamObservabilityEventService.page(new Page<>(current, size), iamObservabilityEventDto);
    }

    /**
     * 获取IamObservability事件（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "IAM统一可观测性事件详情查询", httpMethod = "GET", response = IamObservabilityEventVO.class)
    @HttpRequestLog(value = "IAM统一可观测性事件详情查询")
    @GetMapping("/getById")
    public IamObservabilityEventVO getIamObservabilityEventById(@RequestParam(value = "id") Long id) {
        return iamObservabilityEventService.getById(id);
    }

}
