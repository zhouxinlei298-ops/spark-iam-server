package com.github.sparkzxl.oauth.protection.application.model;

/**
 * 统一批量保护写入结果。
 *
 * @param <T> 业务返回值类型
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
public class UserCenterBatchWriteOutcome<T> {

    private final T value;

    /**
     * 创建批量写入结果。
     *
     * @param value 业务返回值
     */
    public UserCenterBatchWriteOutcome(T value) {
        this.value = value;
    }

    public T getValue() {
        return value;
    }
}
