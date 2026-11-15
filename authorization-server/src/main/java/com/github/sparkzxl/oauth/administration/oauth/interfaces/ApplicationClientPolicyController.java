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
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientPolicyDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientPolicySaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientPolicyUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientPolicyVO;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ApplicationClientPolicyService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 应用客户端策略配置 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/application/application-client-policy")
@Api(tags = {"应用客户端策略配置管理"})
@RequiredArgsConstructor
public class ApplicationClientPolicyController {

    private final ApplicationClientPolicyService applicationClientPolicyService;

    /**
     * 应用客户端策略分页查询。
     *
     * @param current                    当前页
     * @param size                       每页数量
     * @param applicationClientPolicyDto 应用客户端策略请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "应用客户端策略配置分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "应用客户端策略配置分页查询")
    @PostMapping("/page")
    public Page<ApplicationClientPolicyVO> applicationClientPolicyPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                                       @RequestBody ApplicationClientPolicyDTO applicationClientPolicyDto) {
        return applicationClientPolicyService.page(new Page<>(current, size), applicationClientPolicyDto);
    }

    /**
     * 查询应用客户端策略列表。
     *
     * @param applicationClientPolicyDto 应用客户端策略请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "应用客户端策略配置列表查询", httpMethod = "POST", response = ApplicationClientPolicyVO.class)
    @HttpRequestLog(value = "应用客户端策略配置列表查询")
    @PostMapping("/list")
    public List<ApplicationClientPolicyVO> applicationClientPolicyList(@RequestBody ApplicationClientPolicyDTO applicationClientPolicyDto) {
        return applicationClientPolicyService.list(applicationClientPolicyDto);
    }

    /**
     * 获取应用客户端策略（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "应用客户端策略配置详情查询", httpMethod = "GET", response = ApplicationClientPolicyVO.class)
    @HttpRequestLog(value = "应用客户端策略配置详情查询")
    @GetMapping("/getById")
    public ApplicationClientPolicyVO getApplicationClientPolicyById(@RequestParam(value = "id") Long id) {
        return applicationClientPolicyService.getById(id);
    }

    /**
     * 保存应用客户端策略。
     *
     * @param applicationClientPolicySaveDto 应用客户端策略保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "应用客户端策略配置新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "应用客户端策略配置新增")
    @PostMapping("/save")
    public Boolean saveApplicationClientPolicy(@Validated @RequestBody ApplicationClientPolicySaveDTO applicationClientPolicySaveDto) {
        return applicationClientPolicyService.save(applicationClientPolicySaveDto);
    }

    /**
     * 更新应用客户端策略。
     *
     * @param applicationClientPolicyUpdateDto 应用客户端策略更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "应用客户端策略配置修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "应用客户端策略配置修改")
    @PostMapping("/update")
    public Boolean updateApplicationClientPolicy(@Validated @RequestBody ApplicationClientPolicyUpdateDTO applicationClientPolicyUpdateDto) {
        return applicationClientPolicyService.updateById(applicationClientPolicyUpdateDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "应用客户端策略配置删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "应用客户端策略配置删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return applicationClientPolicyService.deleteById(id);
    }
}
