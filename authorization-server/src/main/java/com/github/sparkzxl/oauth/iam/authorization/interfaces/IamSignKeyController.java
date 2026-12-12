package com.github.sparkzxl.oauth.iam.authorization.interfaces;

import com.github.sparkzxl.iam.core.observability.CorrelationContext;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import java.util.List;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.security.SecurityAuditReferenceHasher;
import com.github.sparkzxl.oauth.iam.authorization.application.model.IamSignKeyLifecycleCommand;
import com.github.sparkzxl.oauth.iam.authorization.application.model.IamSignKeyLifecycleVO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.IamSignKeyPublishCommand;
import com.github.sparkzxl.oauth.iam.authorization.application.model.IamSignKeyRuntimeRefreshVO;
import com.github.sparkzxl.oauth.iam.authorization.application.port.CurrentActorProvider;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuardPort;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket;
import com.github.sparkzxl.oauth.sharedkernel.security.AdminPermission;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuarded;
import com.github.sparkzxl.oauth.iam.authorization.application.service.IamSignKeyService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 平台 IAM 签名密钥管理 API。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/platform/signing-keys")
@Api(tags = {"平台签名密钥管理"})
public class IamSignKeyController {

    private final IamSignKeyService service;
    private final SecurityAuditReferenceHasher referenceHasher;
    private final CurrentActorProvider currentActorProvider;
    private final SensitiveOperationGuardPort sensitiveOperationGuard;

    /**
     * 创建签名密钥管理控制器。
     *
     * @param service                 签名密钥生命周期服务
     * @param referenceHasherProvider 安全审计 opaque 引用器提供器
     * @param currentActorProvider    当前受信操作者读取端口
     */
    public IamSignKeyController(IamSignKeyService service,
                                ObjectProvider<SecurityAuditReferenceHasher> referenceHasherProvider,
                                CurrentActorProvider currentActorProvider,
            SensitiveOperationGuardPort sensitiveOperationGuard) {
        this.service = service;
        this.currentActorProvider = currentActorProvider;
        this.sensitiveOperationGuard = sensitiveOperationGuard;
        SecurityAuditReferenceHasher availableHasher = referenceHasherProvider == null
                ? null : referenceHasherProvider.getIfAvailable();
        this.referenceHasher = availableHasher == null ? SecurityAuditReferenceHasher.NO_OP : availableHasher;
    }

    private String actorReference() {
        return referenceHasher.reference(currentActorProvider.requiredActorSubjectId());
    }

    /**
     * 发布。
     *
     * @param command command参数
     * @return 结果对象
     */
    @ApiOperation("发布签名密钥")
    @PostMapping("/publish")
    @SensitiveOperationGuarded("SIGNING_KEY_PUBLISH")
    @AdminPermission("platform:admin")
    public IamSignKeyLifecycleVO publish(@Validated @RequestBody IamSignKeyPublishCommand command) {
        // 廉价校验前置：命令参数非空在证据消费前确认（发布为新建型操作，无实体存在性校验）。
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.SIGNING_KEY_PUBLISH, command.getKeyId(),
                publishGuardParams(command));
        return sensitiveOperationGuard.executeAndReport(ticket, () -> service.publish(command, actorReference(), CorrelationContext.current()));
    }

    private static java.util.Map<String, String> publishGuardParams(IamSignKeyPublishCommand command) {
        java.util.Map<String, String> params = new java.util.LinkedHashMap<>();
        params.put("keyId", command.getKeyId());
        params.put("reasonCode", command.getReasonCode());
        return params;
    }

    /**
     * 激活。
     *
     * @param id      主键ID
     * @param command 命令参数
     * @return 结果对象
     */
    @ApiOperation("激活签名密钥")
    @HttpRequestLog("激活平台签名密钥")
    @PostMapping("/{id}/activate")
    @SensitiveOperationGuarded("SIGNING_KEY_ACTIVATE")
    @AdminPermission("platform:admin")
    public IamSignKeyLifecycleVO activate(@PathVariable Long id,
                                          @Validated @RequestBody IamSignKeyLifecycleCommand command) {
        java.util.Map<String, String> guardParams = new java.util.LinkedHashMap<>();
        guardParams.put("id", String.valueOf(id));
        guardParams.put("stateVersion",
                command.getStateVersion() == null ? "" : String.valueOf(command.getStateVersion()));
        guardParams.put("reasonCode", command.getReasonCode());
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.SIGNING_KEY_ACTIVATE, String.valueOf(id), guardParams);
        return sensitiveOperationGuard.executeAndReport(ticket, () -> service.activate(id, command, actorReference(), CorrelationContext.current()));
    }

    /**
     * 退役。
     *
     * @param id      主键ID
     * @param command command参数
     * @return 结果对象
     */
    @ApiOperation("退役签名密钥")
    @HttpRequestLog("退役平台签名密钥")
    @PostMapping("/{id}/retire")
    @SensitiveOperationGuarded("SIGNING_KEY_RETIRE")
    @AdminPermission("platform:admin")
    public IamSignKeyLifecycleVO retire(@PathVariable Long id,
                                        @Validated @RequestBody IamSignKeyLifecycleCommand command) {
        java.util.Map<String, String> guardParams = new java.util.LinkedHashMap<>();
        guardParams.put("id", String.valueOf(id));
        guardParams.put("stateVersion",
                command.getStateVersion() == null ? "" : String.valueOf(command.getStateVersion()));
        guardParams.put("reasonCode", command.getReasonCode());
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.SIGNING_KEY_RETIRE, String.valueOf(id), guardParams);
        return sensitiveOperationGuard.executeAndReport(ticket, () -> service.retire(id, command, actorReference(), CorrelationContext.current()));
    }

    /**
     * 撤销。
     *
     * @param id      主键ID
     * @param command command参数
     * @return 结果对象
     */
    @ApiOperation("撤销签名密钥")
    @HttpRequestLog("撤销平台签名密钥")
    @PostMapping("/{id}/revoke")
    @SensitiveOperationGuarded("SIGNING_KEY_REVOKE")
    @AdminPermission("platform:admin")
    public IamSignKeyLifecycleVO revoke(@PathVariable Long id,
                                        @Validated @RequestBody IamSignKeyLifecycleCommand command) {
        java.util.Map<String, String> guardParams = new java.util.LinkedHashMap<>();
        guardParams.put("id", String.valueOf(id));
        guardParams.put("stateVersion",
                command.getStateVersion() == null ? "" : String.valueOf(command.getStateVersion()));
        guardParams.put("reasonCode", command.getReasonCode());
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.SIGNING_KEY_REVOKE, String.valueOf(id), guardParams);
        return sensitiveOperationGuard.executeAndReport(ticket, () -> service.revoke(id, command, actorReference(), CorrelationContext.current()));
    }


    /**
     * 手动刷新本节点运行期签名密钥快照。
     *
     * <p>0006 第 5.3 节：无状态变更、不写审计；managed=false 或刷新失败返回
     * refreshed=false 而非 500。多副本下只影响接收本请求的节点，其余节点由
     * 定时收敛器（refresh.enabled=true 时）或逐节点调用收敛。</p>
     *
     * @return 收敛结果，不含密钥材料
     */
    @ApiOperation("刷新本节点签名密钥运行时")
    @HttpRequestLog("刷新本节点签名密钥运行时")
    @PostMapping("/runtime-refresh")
    @AdminPermission("platform:admin")
    public IamSignKeyRuntimeRefreshVO runtimeRefresh() {
        IamSignKeyRuntimeRefreshVO result = service.runtimeRefresh();
        log.info("signing-keys runtime-refresh invoked actor={} refreshed={} activeKid={} keyCount={} lastRefreshError={}",
                actorReference(), result.isRefreshed(), result.getActiveKid(), result.getKeyCount(),
                result.getLastRefreshError());
        return result;
    }

    /**
     * 列表。
     *
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation("列出签名密钥元数据")
    @GetMapping
    public List<IamSignKeyLifecycleVO> list() {
        return service.list();
    }
}