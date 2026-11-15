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
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowEventOutboxDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowEventOutboxSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowEventOutboxUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowEventOutboxVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowEventOutboxService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * Flow事件outbox 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 17:37:38
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/platform/flow-event-outbox")
@Api(tags = {"Flow事件outbox管理"})
@RequiredArgsConstructor
public class FlowEventOutboxController {

    private final FlowEventOutboxService flowEventOutboxService;

    /**
     * 流程事件发件箱分页查询。
     *
     * @param current            当前页
     * @param size               每页数量
     * @param flowEventOutboxDto 流程事件发件箱请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "Flow事件outbox分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "Flow事件outbox分页查询")
    @PostMapping("/page")
    public Page<FlowEventOutboxVO> flowEventOutboxPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                       @RequestBody FlowEventOutboxDTO flowEventOutboxDto) {
        return flowEventOutboxService.page(new Page<>(current, size), flowEventOutboxDto);
    }

    /**
     * 查询流程事件发件箱列表。
     *
     * @param flowEventOutboxDto 流程事件发件箱请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "Flow事件outbox列表查询", httpMethod = "POST", response = FlowEventOutboxVO.class)
    @HttpRequestLog(value = "Flow事件outbox列表查询")
    @PostMapping("/list")
    public List<FlowEventOutboxVO> flowEventOutboxList(@RequestBody FlowEventOutboxDTO flowEventOutboxDto) {
        return flowEventOutboxService.list(flowEventOutboxDto);
    }

    /**
     * 获取流程事件发件箱（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "Flow事件outbox详情查询", httpMethod = "GET", response = FlowEventOutboxVO.class)
    @HttpRequestLog(value = "Flow事件outbox详情查询")
    @GetMapping("/getById")
    public FlowEventOutboxVO getFlowEventOutboxById(@RequestParam(value = "id") Long id) {
        return flowEventOutboxService.getById(id);
    }

}
