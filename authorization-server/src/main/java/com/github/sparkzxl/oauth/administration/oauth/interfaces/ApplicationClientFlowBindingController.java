package com.github.sparkzxl.oauth.administration.oauth.interfaces;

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
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientFlowBindingDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientFlowBindingSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientFlowBindingUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientFlowBindingVO;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ApplicationClientFlowBindingService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 客户端Flow绑定 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:32:48
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/application/application-client-flow-binding")
@Api(tags = {"客户端Flow绑定管理"})
@RequiredArgsConstructor
public class ApplicationClientFlowBindingController {

    private final ApplicationClientFlowBindingService applicationClientFlowBindingService;

    /**
     * 应用客户端流程绑定分页查询。
     *
     * @param current                         当前页
     * @param size                            每页数量
     * @param applicationClientFlowBindingDto 应用客户端流程绑定请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "客户端Flow绑定分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "客户端Flow绑定分页查询")
    @PostMapping("/page")
    public Page<ApplicationClientFlowBindingVO> applicationClientFlowBindingPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                                                 @RequestBody ApplicationClientFlowBindingDTO applicationClientFlowBindingDto) {
        return applicationClientFlowBindingService.page(new Page<>(current, size), applicationClientFlowBindingDto);
    }

    /**
     * 查询应用客户端流程绑定列表。
     *
     * @param applicationClientFlowBindingDto 应用客户端流程绑定请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "客户端Flow绑定列表查询", httpMethod = "POST", response = ApplicationClientFlowBindingVO.class)
    @HttpRequestLog(value = "客户端Flow绑定列表查询")
    @PostMapping("/list")
    public List<ApplicationClientFlowBindingVO> applicationClientFlowBindingList(@RequestBody ApplicationClientFlowBindingDTO applicationClientFlowBindingDto) {
        return applicationClientFlowBindingService.list(applicationClientFlowBindingDto);
    }

    /**
     * 获取应用客户端流程绑定（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "客户端Flow绑定详情查询", httpMethod = "GET", response = ApplicationClientFlowBindingVO.class)
    @HttpRequestLog(value = "客户端Flow绑定详情查询")
    @GetMapping("/getById")
    public ApplicationClientFlowBindingVO getApplicationClientFlowBindingById(@RequestParam(value = "id") Long id) {
        return applicationClientFlowBindingService.getById(id);
    }

    /**
     * 保存应用客户端流程绑定。
     *
     * @param applicationClientFlowBindingSaveDto 应用客户端流程绑定保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "客户端Flow绑定新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "客户端Flow绑定新增")
    @PostMapping("/save")
    public Boolean saveApplicationClientFlowBinding(@Validated @RequestBody ApplicationClientFlowBindingSaveDTO applicationClientFlowBindingSaveDto) {
        return applicationClientFlowBindingService.save(applicationClientFlowBindingSaveDto);
    }

    /**
     * 更新应用客户端流程绑定。
     *
     * @param applicationClientFlowBindingUpdateDto 应用客户端流程绑定更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "客户端Flow绑定修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "客户端Flow绑定修改")
    @PostMapping("/update")
    public Boolean updateApplicationClientFlowBinding(@Validated @RequestBody ApplicationClientFlowBindingUpdateDTO applicationClientFlowBindingUpdateDto) {
        return applicationClientFlowBindingService.updateById(applicationClientFlowBindingUpdateDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "客户端Flow绑定删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "客户端Flow绑定删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return applicationClientFlowBindingService.deleteById(id);
    }
}
