package com.github.sparkzxl.oauth.administration.platform.interfaces;

import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.log.annotation.OptLogRecord;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectionModeStatusVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectionModeSwitchDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectionTaskCreateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectionTaskVO;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuardPort;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket;
import com.github.sparkzxl.oauth.sharedkernel.security.AdminPermission;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuarded;
import com.github.sparkzxl.oauth.administration.platform.application.service.DataProtectionAdminApplicationService;
import com.github.sparkzxl.core.util.ArgumentAssert;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 数据保护管理端控制器。
 *
 * @author zhouxinlei
 * @since 2026-10-13
 */
@ResponseResult
@RestController
@RequestMapping("/admin/data-protection")
@Api(tags = {"数据保护"})
@RequiredArgsConstructor
public class DataProtectionAdminController {

    private final DataProtectionAdminApplicationService adminApplicationService;
    private final SensitiveOperationGuardPort sensitiveOperationGuard;

    /**
     * 查询运行模式状态。
     *
     * @return 模式状态
     */
    @ApiOperation(value = "查询保护运行模式状态", httpMethod = "GET", response = ProtectionModeStatusVO.class)
    @HttpRequestLog(value = "查询保护运行模式状态")
    @GetMapping("/mode")
    public ProtectionModeStatusVO modeStatus() {
        return adminApplicationService.modeStatus();
    }

    /**
     * 受控切换运行模式。
     *
     * @param dto 切换请求
     * @return 切换后状态
     */
    @ApiOperation(value = "切换保护运行模式", httpMethod = "POST", response = ProtectionModeStatusVO.class)
    @OptLogRecord(category = "数据保护", template = "切换保护运行模式")
    @PostMapping("/mode/switch")
    @SensitiveOperationGuarded("DATA_PROTECTION_MODE_SWITCH")
    @AdminPermission("platform:admin")
    public ProtectionModeStatusVO switchMode(@RequestBody ProtectionModeSwitchDTO dto) {
        // 廉价校验前置：expectedVersion 非空在证据消费前确认（仅 master 租户等校验在服务内，消费后失败=重新验证，已记录）。
        ArgumentAssert.notNull(dto.getExpectedVersion(), "expectedVersion 不能为空");
        java.util.Map<String, String> params = new java.util.LinkedHashMap<>();
        params.put("expectedVersion", String.valueOf(dto.getExpectedVersion()));
        params.put("featureStatus", dto.getFeatureStatus() == null ? "" : dto.getFeatureStatus());
        params.put("runtimeMode", dto.getRuntimeMode() == null ? "" : dto.getRuntimeMode());
        params.put("taskId", dto.getTaskId() == null ? "" : dto.getTaskId());
        String reference = dto.getTaskId() == null || dto.getTaskId().trim().isEmpty()
                ? "mode-switch" : dto.getTaskId();
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.DATA_PROTECTION_MODE_SWITCH, reference, params);
        return sensitiveOperationGuard.executeAndReport(ticket, () -> adminApplicationService.switchMode(dto));
    }

    /**
     * 创建一键加密或解密任务。
     *
     * @param dto 任务请求
     * @return 任务视图
     */
    @ApiOperation(value = "创建数据保护任务", httpMethod = "POST", response = ProtectionTaskVO.class)
    @OptLogRecord(category = "数据保护", template = "创建数据保护任务「#{[operationType]}」")
    @PostMapping("/tasks")
    @SensitiveOperationGuarded("DATA_PROTECTION_TASK_CREATE")
    @AdminPermission("platform:admin")
    public ProtectionTaskVO createTask(@RequestBody ProtectionTaskCreateDTO dto) {
        // 廉价校验前置：operationType/reasonCode 非空在证据消费前确认；taskId 由服务端生成，hash 不含。
        ArgumentAssert.notBlank(dto.getOperationType(), "operationType 不能为空");
        ArgumentAssert.notBlank(dto.getReasonCode(), "reasonCode 不能为空");
        java.util.Map<String, String> params = new java.util.LinkedHashMap<>();
        params.put("operationType", dto.getOperationType());
        params.put("reasonCode", dto.getReasonCode());
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.DATA_PROTECTION_TASK_CREATE, dto.getOperationType(), params);
        return sensitiveOperationGuard.executeAndReport(ticket, () -> adminApplicationService.createTask(dto));
    }

    /**
     * 查询任务状态。
     *
     * @param taskId 任务 ID
     * @return 任务视图
     */
    @ApiOperation(value = "查询数据保护任务", httpMethod = "GET", response = ProtectionTaskVO.class)
    @HttpRequestLog(value = "查询数据保护任务")
    @GetMapping("/tasks/{taskId}")
    public ProtectionTaskVO getTask(@PathVariable("taskId") String taskId) {
        return adminApplicationService.getTask(taskId);
    }

    /**
     * 暂停任务。
     *
     * @param taskId 任务 ID
     * @return 任务视图
     */
    @ApiOperation(value = "暂停数据保护任务", httpMethod = "POST", response = ProtectionTaskVO.class)
    @OptLogRecord(bizNo = "#p0", category = "数据保护", template = "暂停数据保护任务")
    @PostMapping("/tasks/{taskId}/pause")
    public ProtectionTaskVO pauseTask(@PathVariable("taskId") String taskId) {
        return adminApplicationService.pauseTask(taskId);
    }

    /**
     * 恢复任务。
     *
     * @param taskId 任务 ID
     * @return 任务视图
     */
    @ApiOperation(value = "恢复数据保护任务", httpMethod = "POST", response = ProtectionTaskVO.class)
    @OptLogRecord(bizNo = "#p0", category = "数据保护", template = "恢复数据保护任务")
    @PostMapping("/tasks/{taskId}/resume")
    public ProtectionTaskVO resumeTask(@PathVariable("taskId") String taskId) {
        return adminApplicationService.resumeTask(taskId);
    }

    /**
     * 取消任务。
     *
     * @param taskId 任务 ID
     * @return 任务视图
     */
    @ApiOperation(value = "取消数据保护任务", httpMethod = "POST", response = ProtectionTaskVO.class)
    @OptLogRecord(bizNo = "#p0", category = "数据保护", template = "取消数据保护任务")
    @PostMapping("/tasks/{taskId}/cancel")
    public ProtectionTaskVO cancelTask(@PathVariable("taskId") String taskId) {
        return adminApplicationService.cancelTask(taskId);
    }
}
