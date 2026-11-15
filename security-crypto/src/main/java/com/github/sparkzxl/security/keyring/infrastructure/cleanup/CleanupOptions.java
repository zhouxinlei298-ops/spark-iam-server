package com.github.sparkzxl.security.keyring.infrastructure.cleanup;

import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Cleanup选项。
 *
 * @author zhouxinlei
 * @see com.github.sparkzxl.security.keyring.api.SecurityKeyPurpose
 * @since 2026-10-07
 */
public final class CleanupOptions {
    /**
     * NONE 不连接，INSPECT 只读，两个 RESET 分支严格限定为各自的白名单。
     *
     * @author zhouxinlei
     * @since 2026-10-07
     */
    public enum Action {
        NONE,
        INSPECT,
        RESET_SENSITIVE,
        RESET_AUDIT
    }

    /**
     * 本次动作；默认 NONE，不连接数据库。
     */
    public Action action = Action.NONE;

    /**
     * 是否执行 reset DML；默认 false，仍需其余确认守卫。
     */
    public boolean execute;

    /**
     * 执行来源；必须显式提供 LOCAL。
     */
    public String runnerOrigin;

    /**
     * 目标环境；只允许显式 DEV 或 TEST。
     */
    public String targetEnvironment;

    /**
     * 执行确认短语；execute=true 时必须完全匹配预定义文本。
     */
    public String confirmationPhrase;

    /**
     * 唯一执行标识；执行时必填，pending/done 标记阻止重复。
     */
    public String executionId;

    /**
     * 不含凭据或路由参数的显式 JDBC 地址；禁止生产目标。
     */
    public String jdbcUrl;

    /**
     * 精确登记的 catalog/schema 标识，不能扩展 SQL 范围。
     */
    public String expectedSchema;

    /**
     * registered目标
     */
    public Set<String> registeredTargets = new LinkedHashSet<>();

    /**
     * 持久化的当前用户 owner-only 目录；不得更换或清空以重放任务。
     */
    public Path markerDirectory;

    /**
     * business写入Frozen
     */
    public boolean businessWritesFrozen;

    /**
     * 后台写入任务已停止的独立操作人确认。
     */
    public boolean backgroundTasksStopped;

    /**
     * audit dispatcher/archive consumer 已停止的独立操作人确认。
     */
    public boolean auditConsumersStopped;
}
