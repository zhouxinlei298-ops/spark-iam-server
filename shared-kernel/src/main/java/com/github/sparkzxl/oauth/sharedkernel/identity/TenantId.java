package com.github.sparkzxl.oauth.sharedkernel.identity;

import java.io.Serializable;

/**
 * 租户ID。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
public final class TenantId implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String value;

    private TenantId(String value) {
        this.value = value;
    }

    /**
     * 创建租户ID实例。
     *
     * @param value 租户ID值
     * @return 租户ID
     */
    public static TenantId of(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("tenantId must not be blank");
        }
        return new TenantId(value);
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
        return this == other || other instanceof TenantId && value.equals(((TenantId) other).value);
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
