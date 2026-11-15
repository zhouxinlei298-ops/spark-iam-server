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
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationTokenPolicyDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationTokenPolicySaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationTokenPolicyUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationTokenPolicyVO;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ApplicationTokenPolicyService;
import com.github.sparkzxl.oauth.administration.shared.contract.token.AuthorizationRecordQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.token.AuthorizationRecordSnapshot;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import java.util.Collections;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuardPort;
import com.github.sparkzxl.oauth.sharedkernel.security.AdminPermission;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuarded;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket;

/**
 * <p>
 * 应用令牌TTL覆盖策略 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/application/application-token-policy")
@Api(tags = {"应用令牌TTL覆盖策略管理"})
@RequiredArgsConstructor
public class ApplicationTokenPolicyController {

    private final ApplicationTokenPolicyService applicationTokenPolicyService;
    private final SensitiveOperationGuardPort sensitiveOperationGuard;
    private final ObjectProvider<AuthorizationRecordQuery> authorizationRecordQueryProvider;

    /**
     * 应用令牌策略分页查询。
     *
     * @param current                   当前页
     * @param size                      每页数量
     * @param applicationTokenPolicyDto 应用令牌策略请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "应用令牌TTL覆盖策略分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "应用令牌TTL覆盖策略分页查询")
    @PostMapping("/page")
    public Page<ApplicationTokenPolicyVO> applicationTokenPolicyPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                                     @RequestBody ApplicationTokenPolicyDTO applicationTokenPolicyDto) {
        return applicationTokenPolicyService.page(new Page<>(current, size), applicationTokenPolicyDto);
    }

    /**
     * 查询应用令牌策略列表。
     *
     * @param applicationTokenPolicyDto 应用令牌策略请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "应用令牌TTL覆盖策略列表查询", httpMethod = "POST", response = ApplicationTokenPolicyVO.class)
    @HttpRequestLog(value = "应用令牌TTL覆盖策略列表查询")
    @PostMapping("/list")
    public List<ApplicationTokenPolicyVO> applicationTokenPolicyList(@RequestBody ApplicationTokenPolicyDTO applicationTokenPolicyDto) {
        return applicationTokenPolicyService.list(applicationTokenPolicyDto);
    }

    /**
     * 获取应用令牌策略（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "应用令牌TTL覆盖策略详情查询", httpMethod = "GET", response = ApplicationTokenPolicyVO.class)
    @HttpRequestLog(value = "应用令牌TTL覆盖策略详情查询")
    @GetMapping("/getById")
    public ApplicationTokenPolicyVO getApplicationTokenPolicyById(@RequestParam(value = "id") Long id) {
        return applicationTokenPolicyService.getById(id);
    }

    /**
     * 保存应用令牌策略。
     *
     * @param applicationTokenPolicySaveDto 应用令牌策略保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "应用令牌TTL覆盖策略新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "应用令牌TTL覆盖策略新增")
    @PostMapping("/save")
    public Boolean saveApplicationTokenPolicy(@Validated @RequestBody ApplicationTokenPolicySaveDTO applicationTokenPolicySaveDto) {
        return applicationTokenPolicyService.save(applicationTokenPolicySaveDto);
    }

    /**
     * 更新应用令牌策略。
     *
     * @param applicationTokenPolicyUpdateDto 应用令牌策略更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "应用令牌TTL覆盖策略修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "应用令牌TTL覆盖策略修改")
    @PostMapping("/update")
    @SensitiveOperationGuarded(SensitiveOperationGuardPort.APPLICATION_CLIENT_WRITE)
    @AdminPermission("platform:admin")
    public Boolean updateApplicationTokenPolicy(@Validated @RequestBody ApplicationTokenPolicyUpdateDTO applicationTokenPolicyUpdateDto) {
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.APPLICATION_CLIENT_WRITE, String.valueOf(applicationTokenPolicyUpdateDto.getId()),
                Collections.singletonMap("id", String.valueOf(applicationTokenPolicyUpdateDto.getId())));
        return sensitiveOperationGuard.executeAndReport(ticket, () -> applicationTokenPolicyService.updateById(applicationTokenPolicyUpdateDto));
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "应用令牌TTL覆盖策略删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "应用令牌TTL覆盖策略删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return applicationTokenPolicyService.deleteById(id);
    }

    /**
     * 查询授权记录。
     *
     * @param appId 应用ID
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "查询应用授权记录", httpMethod = "GET", response = AuthorizationRecordSnapshot.class)
    @HttpRequestLog(value = "查询应用授权记录")
    @GetMapping("/authorization-records")
    public List<AuthorizationRecordSnapshot> authorizationRecords(@RequestParam(value = "appId") String appId) {
        AuthorizationRecordQuery query = authorizationRecordQueryProvider.getIfAvailable();
        if (query == null) {
            return java.util.Collections.emptyList();
        }
        return query.findByAppId(appId);
    }

    /**
     * 撤销授权记录。
     *
     * @param appId 应用ID
     * @return 受影响行数
     */
    @ApiOperation(value = "撤销应用所有授权记录", httpMethod = "DELETE", response = Integer.class)
    @HttpRequestLog(value = "撤销应用所有授权记录")
    @DeleteMapping("/authorization-records/revoke")
    public Integer revokeAuthorizationRecords(@RequestParam(value = "appId") String appId) {
        AuthorizationRecordQuery query = authorizationRecordQueryProvider.getIfAvailable();
        if (query == null) {
            return 0;
        }
        return query.revokeByAppId(appId);
    }
}
