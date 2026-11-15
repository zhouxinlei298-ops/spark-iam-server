package com.github.sparkzxl.oauth.sharedkernel.application;

import java.io.Serializable;

/**
 * 应用ID。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
public final class ApplicationId implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String value;

    private ApplicationId(String value) {
        this.value = value;
    }

    /**
     * 创建应用ID实例。
     *
     * @param value 应用ID值
     * @return 应用ID
     */
    public static ApplicationId of(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("applicationId must not be blank");
        }
        return new ApplicationId(value);
    }

    /**
     * 获取值。
     *
     * @return 字符串结果
     */
    public String getValue() {
        return value;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof ApplicationId && value.equals(((ApplicationId) other).value);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int hashCode() {
        return value.hashCode();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        return value;
    }
}
