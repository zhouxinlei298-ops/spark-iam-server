package com.github.sparkzxl.oauth.sharedkernel.identity;

import java.io.Serializable;

/**
 * 主体ID。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
public final class SubjectId implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String value;

    private SubjectId(String value) {
        this.value = value;
    }

    /**
     * 创建主体ID实例。
     *
     * @param value 主体ID值
     * @return 主体ID
     */
    public static SubjectId of(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("subjectId must not be blank");
        }
        return new SubjectId(value);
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
        return this == other || other instanceof SubjectId && value.equals(((SubjectId) other).value);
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
