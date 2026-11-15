package com.github.sparkzxl.oauth.protection.domain.repository;

import com.github.sparkzxl.oauth.protection.infrastructure.entity.ProtectionModeState;

/**
 * 运行模式状态持久化边界。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
public interface ProtectionModeStateRepository {

    /**
     * 读取指定治理范围状态。
     *
     * @param scopeType 治理范围类型
     * @param scopeId   治理范围标识
     * @return 状态记录，不存在时返回 null
     */
    ProtectionModeState get(String scopeType, String scopeId);

    /**
     * 仅在唯一键不存在时写入初始状态。
     *
     * @param state 初始状态
     * @return true 表示写入成功，false 表示已存在
     */
    boolean insertIfAbsent(ProtectionModeState state);

    /**
     * 按模式版本 CAS 更新治理状态。
     *
     * @param expectedVersion 预期模式版本
     * @param state           更新字段
     * @return 更新成功时返回 true
     */
    boolean compareAndSwitch(long expectedVersion, ProtectionModeState state);
}
