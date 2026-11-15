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
import com.github.sparkzxl.oauth.administration.platform.application.model.OperateLogDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.OperateLogVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.OperateLogService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Operate日志控制器。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@ResponseResult
@RestController
@RequestMapping("/admin/operate-log")
@Api(tags = {"操作审计查询"})
@RequiredArgsConstructor
public class OperateLogController {

    private final OperateLogService operateLogService;

    /**
     * 分页。
     *
     * @param current 当前页
     * @param size    每页数量
     * @param query   查询参数
     * @return 分页结果
     */
    @ApiOperation(value = "操作审计分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10")
    })
    @HttpRequestLog(value = "操作审计分页查询")
    @PostMapping("/page")
    public Page<OperateLogVO> page(@RequestParam Integer current,
                                   @RequestParam Integer size,
                                   @RequestBody OperateLogDTO query) {
        return operateLogService.page(new Page<>(current, size), query);
    }

    /**
     * 列表。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "操作审计列表查询", httpMethod = "POST", response = OperateLogVO.class)
    @HttpRequestLog(value = "操作审计列表查询")
    @PostMapping("/list")
    public List<OperateLogVO> list(@RequestBody OperateLogDTO query) {
        return operateLogService.list(query);
    }

    /**
     * get（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "操作审计详情查询", httpMethod = "GET", response = OperateLogVO.class)
    @HttpRequestLog(value = "操作审计详情查询")
    @GetMapping("/getById")
    public OperateLogVO getById(@RequestParam Long id) {
        return operateLogService.getById(id);
    }
}
