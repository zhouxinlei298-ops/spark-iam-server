package com.github.sparkzxl.oauth.protection.application.port;

import com.github.sparkzxl.oauth.protection.application.model.ProtectionModeSwitchCommand;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionModeView;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionTaskCreateCommand;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionTaskView;

/**
 * 数据保护管理端操作端口。
 *
 * <p>调用方负责解析管理端身份与当前租户，端口只接收显式命令并返回只读视图。</p>
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
public interface ProtectionAdministrationOperations {

    /**
     * 查询当前全局运行模式。
     *
     * @return 模式视图
     */
    ProtectionModeView modeStatus();

    /**
     * 受控切换运行模式。
     *
     * @param command 切换命令
     * @return 切换后模式视图
     */
    ProtectionModeView switchMode(ProtectionModeSwitchCommand command);

    /**
     * 创建当前租户的批量保护任务。
     *
     * @param command 创建命令
     * @return 任务视图
     */
    ProtectionTaskView createTask(ProtectionTaskCreateCommand command);

    /**
     * 查询当前租户任务。
     *
     * @param tenantId 租户 ID
     * @param taskId   任务 ID
     * @return 任务视图
     */
    ProtectionTaskView getTask(String tenantId, String taskId);

    /**
     * 暂停任务。
     *
     * @param tenantId 租户 ID
     * @param taskId   任务 ID
     * @return 任务视图
     */
    ProtectionTaskView pauseTask(String tenantId, String taskId);

    /**
     * 恢复任务。
     *
     * @param tenantId 租户 ID
     * @param taskId   任务 ID
     * @return 任务视图
     */
    ProtectionTaskView resumeTask(String tenantId, String taskId);

    /**
     * 取消任务。
     *
     * @param tenantId 租户 ID
     * @param taskId   任务 ID
     * @return 任务视图
     */
    ProtectionTaskView cancelTask(String tenantId, String taskId);
}
