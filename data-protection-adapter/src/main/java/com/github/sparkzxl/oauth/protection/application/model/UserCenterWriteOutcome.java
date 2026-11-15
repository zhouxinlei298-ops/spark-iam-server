package com.github.sparkzxl.oauth.protection.application.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 统一保护写入结果。
 *
 * @param <T> 业务返回值类型
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
public class UserCenterWriteOutcome<T> {

    private final T value;
    private final Map<String, String> maskedValues;

    /**
     * 创建写入结果。
     *
     * @param value        业务返回值
     * @param maskedValues 掩码值
     */
    public UserCenterWriteOutcome(T value, Map<String, String> maskedValues) {
        this.value = value;
        this.maskedValues = maskedValues == null ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(maskedValues));
    }

    public T getValue() {
        return value;
    }

    public Map<String, String> getMaskedValues() {
        return maskedValues;
    }

    public String maskedValue(String fieldCode) {
        return maskedValues.get(fieldCode);
    }
}
