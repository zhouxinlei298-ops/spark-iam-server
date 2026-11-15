package com.github.sparkzxl.oauth.protection.application.port;

import com.github.sparkzxl.oauth.protection.application.model.ProtectionModeInitializationCommand;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionModeTransitionCommand;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionModeSnapshot;

/**
 * 运行模式状态读取与显式初始化边界。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
public interface ProtectionModeStateStore {

    /**
     * 读取当前 GLOBAL 状态；未初始化时返回 null。
     *
     * @return 当前快照或 null
     */
    ProtectionModeSnapshot snapshotOrNull();

    /**
     * 读取当前 GLOBAL 状态，未初始化时 fail-closed。
     *
     * @return 当前快照
     */
    ProtectionModeSnapshot requireSnapshot();

    /**
     * 仅在状态表为空时写入显式初始化状态，已有状态不覆盖。
     *
     * @param command 初始化命令
     * @return 初始化后或已有状态快照
     */
    ProtectionModeSnapshot initializeIfAbsent(ProtectionModeInitializationCommand command);

    /**
     * 按预期版本受控切换运行模式；版本冲突时 fail-closed。
     *
     * @param expectedVersion 预期模式版本
     * @param command         切换命令
     * @return 切换后的状态快照
     */
    ProtectionModeSnapshot compareAndSwitch(long expectedVersion, ProtectionModeTransitionCommand command);
}
