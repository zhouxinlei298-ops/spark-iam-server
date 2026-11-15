package com.github.sparkzxl.oauth.administration.oauth.interfaces;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.log.annotation.OptLogRecord;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiImplicitParams;
import io.swagger.annotations.ApiOperation;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationSecurityPolicyDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationSecurityPolicySaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationSecurityPolicyUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationSecurityPolicyVO;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ApplicationSecurityPolicyService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import java.util.Collections;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuardPort;
import com.github.sparkzxl.oauth.sharedkernel.security.AdminPermission;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuarded;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket;

/**
 * <p>
 * 应用安全策略 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/application/application-security-policy")
@Api(tags = {"应用安全策略管理"})
@RequiredArgsConstructor
public class ApplicationSecurityPolicyController {

    private final ApplicationSecurityPolicyService applicationSecurityPolicyService;
    private final SensitiveOperationGuardPort sensitiveOperationGuard;

    /**
     * 应用安全策略分页查询。
     *
     * @param current                      当前页
     * @param size                         每页数量
     * @param applicationSecurityPolicyDto 应用安全策略请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "应用安全策略分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "应用安全策略分页查询")
    @PostMapping("/page")
    public Page<ApplicationSecurityPolicyVO> applicationSecurityPolicyPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                                           @RequestBody ApplicationSecurityPolicyDTO applicationSecurityPolicyDto) {
        return applicationSecurityPolicyService.page(new Page<>(current, size), applicationSecurityPolicyDto);
    }

    /**
     * 查询应用安全策略列表。
     *
     * @param applicationSecurityPolicyDto 应用安全策略请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "应用安全策略列表查询", httpMethod = "POST", response = ApplicationSecurityPolicyVO.class)
    @HttpRequestLog(value = "应用安全策略列表查询")
    @PostMapping("/list")
    public List<ApplicationSecurityPolicyVO> applicationSecurityPolicyList(@RequestBody ApplicationSecurityPolicyDTO applicationSecurityPolicyDto) {
        return applicationSecurityPolicyService.list(applicationSecurityPolicyDto);
    }

    /**
     * 获取应用安全策略（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "应用安全策略详情查询", httpMethod = "GET", response = ApplicationSecurityPolicyVO.class)
    @HttpRequestLog(value = "应用安全策略详情查询")
    @GetMapping("/getById")
    public ApplicationSecurityPolicyVO getApplicationSecurityPolicyById(@RequestParam(value = "id") Long id) {
        return applicationSecurityPolicyService.getById(id);
    }

    /**
     * 保存应用安全策略。
     *
     * @param applicationSecurityPolicySaveDto 应用安全策略保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "应用安全策略新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "应用安全策略新增")
    @OptLogRecord(bizNo = "#p0.appId", category = "应用安全策略", template = "新增应用安全策略，所属应用「#{[appId]}」")
    @PostMapping("/save")
    public Boolean saveApplicationSecurityPolicy(@Validated @RequestBody ApplicationSecurityPolicySaveDTO applicationSecurityPolicySaveDto) {
        return applicationSecurityPolicyService.save(applicationSecurityPolicySaveDto);
    }

    /**
     * 更新应用安全策略。
     *
     * @param applicationSecurityPolicyUpdateDto 应用安全策略更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "应用安全策略修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "应用安全策略修改")
    @OptLogRecord(bizNo = "#p0.id", category = "应用安全策略", template = "修改应用安全策略，所属应用「#{[appId]}」")
    @PostMapping("/update")
    @SensitiveOperationGuarded(SensitiveOperationGuardPort.APPLICATION_CLIENT_WRITE)
    @AdminPermission("platform:admin")
    public Boolean updateApplicationSecurityPolicy(@Validated @RequestBody ApplicationSecurityPolicyUpdateDTO applicationSecurityPolicyUpdateDto) {
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.APPLICATION_CLIENT_WRITE, String.valueOf(applicationSecurityPolicyUpdateDto.getId()),
                Collections.singletonMap("id", String.valueOf(applicationSecurityPolicyUpdateDto.getId())));
        return sensitiveOperationGuard.executeAndReport(ticket, () -> applicationSecurityPolicyService.updateById(applicationSecurityPolicyUpdateDto));
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "应用安全策略删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "应用安全策略删除")
    @OptLogRecord(bizNo = "#p0", category = "应用安全策略", template = "删除应用安全策略")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return applicationSecurityPolicyService.deleteById(id);
    }

    /**
     * 解锁。
     *
     * @param appId 应用ID
     * @return 是否成功
     */
    @ApiOperation(value = "解除应用客户端认证锁定", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "解除应用客户端认证锁定")
    @OptLogRecord(bizNo = "#p0", category = "应用安全策略", template = "解除应用客户端认证锁定")
    @PostMapping("/unlock")
    @SensitiveOperationGuarded(SensitiveOperationGuardPort.APPLICATION_CLIENT_WRITE)
    @AdminPermission("platform:admin")
    public Boolean unlock(@RequestParam(value = "appId") String appId) {
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.APPLICATION_CLIENT_WRITE, String.valueOf(appId),
                Collections.singletonMap("id", String.valueOf(appId)));
        return sensitiveOperationGuard.executeAndReport(ticket, () -> applicationSecurityPolicyService.unlock(appId));
    }
}
