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
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientScopeDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientScopeSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientScopeUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientScopeVO;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ApplicationClientScopeService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import java.util.Collections;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuardPort;
import com.github.sparkzxl.oauth.sharedkernel.security.AdminPermission;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuarded;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket;

/**
 * <p>
 * 客户端Scope关联表 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/application/application-client-scope")
@Api(tags = {"客户端Scope关联表管理"})
@RequiredArgsConstructor
public class ApplicationClientScopeController {

    private final ApplicationClientScopeService applicationClientScopeService;
    private final SensitiveOperationGuardPort sensitiveOperationGuard;

    /**
     * 应用客户端作用域分页查询。
     *
     * @param current                   当前页
     * @param size                      每页数量
     * @param applicationClientScopeDto 应用客户端作用域请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "客户端Scope关联表分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "客户端Scope关联表分页查询")
    @PostMapping("/page")
    public Page<ApplicationClientScopeVO> applicationClientScopePage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                                     @RequestBody ApplicationClientScopeDTO applicationClientScopeDto) {
        return applicationClientScopeService.page(new Page<>(current, size), applicationClientScopeDto);
    }

    /**
     * 查询应用客户端作用域列表。
     *
     * @param applicationClientScopeDto 应用客户端作用域请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "客户端Scope关联表列表查询", httpMethod = "POST", response = ApplicationClientScopeVO.class)
    @HttpRequestLog(value = "客户端Scope关联表列表查询")
    @PostMapping("/list")
    public List<ApplicationClientScopeVO> applicationClientScopeList(@RequestBody ApplicationClientScopeDTO applicationClientScopeDto) {
        return applicationClientScopeService.list(applicationClientScopeDto);
    }

    /**
     * 获取应用客户端作用域（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "客户端Scope关联表详情查询", httpMethod = "GET", response = ApplicationClientScopeVO.class)
    @HttpRequestLog(value = "客户端Scope关联表详情查询")
    @GetMapping("/getById")
    public ApplicationClientScopeVO getApplicationClientScopeById(@RequestParam(value = "id") Long id) {
        return applicationClientScopeService.getById(id);
    }

    /**
     * 保存应用客户端作用域。
     *
     * @param applicationClientScopeSaveDto 应用客户端作用域保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "客户端Scope关联表新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "客户端Scope关联表新增")
    @PostMapping("/save")
    @SensitiveOperationGuarded(SensitiveOperationGuardPort.APPLICATION_CLIENT_WRITE)
    @AdminPermission("platform:admin")
    public Boolean saveApplicationClientScope(@Validated @RequestBody ApplicationClientScopeSaveDTO applicationClientScopeSaveDto) {
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.APPLICATION_CLIENT_WRITE, String.valueOf(applicationClientScopeSaveDto.getId() != null ? applicationClientScopeSaveDto.getId() : applicationClientScopeSaveDto.getAppId()),
                Collections.singletonMap("id", String.valueOf(applicationClientScopeSaveDto.getId() != null ? applicationClientScopeSaveDto.getId() : applicationClientScopeSaveDto.getAppId())));
        return sensitiveOperationGuard.executeAndReport(ticket, () -> applicationClientScopeService.save(applicationClientScopeSaveDto));
    }

    /**
     * 更新应用客户端作用域。
     *
     * @param applicationClientScopeUpdateDto 应用客户端作用域更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "客户端Scope关联表修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "客户端Scope关联表修改")
    @PostMapping("/update")
    public Boolean updateApplicationClientScope(@Validated @RequestBody ApplicationClientScopeUpdateDTO applicationClientScopeUpdateDto) {
        return applicationClientScopeService.updateById(applicationClientScopeUpdateDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "客户端Scope关联表删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "客户端Scope关联表删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return applicationClientScopeService.deleteById(id);
    }
}
