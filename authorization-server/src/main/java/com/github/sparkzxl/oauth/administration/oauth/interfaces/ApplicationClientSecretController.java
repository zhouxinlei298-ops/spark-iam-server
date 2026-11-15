package com.github.sparkzxl.oauth.administration.oauth.interfaces;

import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.log.annotation.OptLogRecord;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import java.util.List;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientSecretIssueResult;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientSecretView;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ApplicationClientSecretService;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuardPort;
import com.github.sparkzxl.oauth.sharedkernel.security.AdminPermission;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuarded;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientSecretIssueDTO;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 应用客户端密钥控制器。
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
@ResponseResult
@RestController
@RequestMapping("/admin/application/application-client-secret")
@Api(tags = {"应用客户端密钥管理"})
@RequiredArgsConstructor
public class ApplicationClientSecretController {

    private final ApplicationClientSecretService applicationClientSecretService;
    private final SensitiveOperationGuardPort sensitiveOperationGuard;

    /**
     * 生成。
     *
     * @param request 请求参数
     * @return 处理结果
     */
    @ApiOperation(value = "生成应用客户端密钥", httpMethod = "POST", response = ApplicationClientSecretIssueResult.class)
    @HttpRequestLog(value = "生成应用客户端密钥")
    @OptLogRecord(bizNo = "#p0.appId", category = "应用客户端密钥", template = "生成应用客户端密钥")
    @PostMapping("/generate")
    @SensitiveOperationGuarded("CLIENT_SECRET_GENERATE")
    @AdminPermission("platform:admin")
    public ApplicationClientSecretIssueResult generate(@Validated @RequestBody ApplicationClientSecretIssueDTO request) {
        // 051 评审修复：expiresAt 参与注册表哈希，遗漏会使"设置到期时间"的签发验证后必失配。
        java.util.Map<String, String> guardParams = new java.util.LinkedHashMap<>();
        guardParams.put("appId", request.getAppId());
        guardParams.put("expiresAt", request.getExpiresAt() == null ? "" : String.valueOf(request.getExpiresAt()));
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.CLIENT_SECRET_GENERATE, request.getAppId(), guardParams);
        return sensitiveOperationGuard.executeAndReport(ticket,
                () -> applicationClientSecretService.generate(request.getAppId(), request.getExpiresAt()));
    }

    /**
     * 轮换。
     *
     * @param request 请求参数
     * @return 处理结果
     */
    @ApiOperation(value = "轮换应用客户端密钥", httpMethod = "POST", response = ApplicationClientSecretIssueResult.class)
    @HttpRequestLog(value = "轮换应用客户端密钥")
    @OptLogRecord(bizNo = "#p0.appId", category = "应用客户端密钥", template = "轮换应用客户端密钥")
    @PostMapping("/rotate")
    @SensitiveOperationGuarded("CLIENT_SECRET_ROTATE")
    @AdminPermission("platform:admin")
    public ApplicationClientSecretIssueResult rotate(@Validated @RequestBody ApplicationClientSecretIssueDTO request) {
        java.util.Map<String, String> guardParams = new java.util.LinkedHashMap<>();
        guardParams.put("appId", request.getAppId());
        guardParams.put("expiresAt", request.getExpiresAt() == null ? "" : String.valueOf(request.getExpiresAt()));
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.CLIENT_SECRET_ROTATE, request.getAppId(), guardParams);
        return sensitiveOperationGuard.executeAndReport(ticket,
                () -> applicationClientSecretService.rotate(request.getAppId(), request.getExpiresAt()));
    }

    /**
     * 撤销。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "吊销应用客户端密钥", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "吊销应用客户端密钥")
    @OptLogRecord(bizNo = "#p0", category = "应用客户端密钥", template = "吊销应用客户端密钥")
    @PostMapping("/{id}/revoke")
    @SensitiveOperationGuarded("CLIENT_SECRET_REVOKE")
    @AdminPermission("platform:admin")
    public Boolean revoke(@PathVariable Long id) {
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.CLIENT_SECRET_REVOKE, String.valueOf(id),
                java.util.Collections.singletonMap("id", String.valueOf(id)));
        return sensitiveOperationGuard.executeAndReport(ticket,
                () -> applicationClientSecretService.revoke(id));
    }

    /**
     * 列表。
     *
     * @param appId 应用ID
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "查询应用客户端密钥元数据", httpMethod = "GET", response = ApplicationClientSecretView.class)
    @GetMapping("/list")
    public List<ApplicationClientSecretView> list(@RequestParam String appId) {
        return applicationClientSecretService.listByApplication(appId);
    }
}
