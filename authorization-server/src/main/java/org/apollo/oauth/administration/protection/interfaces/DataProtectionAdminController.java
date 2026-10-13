package org.apollo.oauth.administration.protection.interfaces;

import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.log.annotation.OptLogRecord;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.apollo.oauth.administration.protection.application.model.ProtectionModeStatusVO;
import org.apollo.oauth.administration.protection.application.model.ProtectionModeSwitchDTO;
import org.apollo.oauth.administration.protection.application.model.ProtectionTaskCreateDTO;
import org.apollo.oauth.administration.protection.application.model.ProtectionTaskVO;
import org.apollo.oauth.administration.protection.application.service.DataProtectionAdminApplicationService;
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
    public ProtectionModeStatusVO switchMode(@RequestBody ProtectionModeSwitchDTO dto) {
        return adminApplicationService.switchMode(dto);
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
    public ProtectionTaskVO createTask(@RequestBody ProtectionTaskCreateDTO dto) {
        return adminApplicationService.createTask(dto);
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
