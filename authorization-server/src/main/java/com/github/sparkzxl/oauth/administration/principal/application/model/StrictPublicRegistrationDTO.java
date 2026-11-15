package com.github.sparkzxl.oauth.administration.principal.application.model;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * <p>
 * 公共注册严格请求基类
 * </p>
 * <p>
 * 在反序列化阶段捕获未知字段，供匿名安全入口统一拒绝扩展字段，避免请求契约漂移。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-27 00:00:00
 */
public abstract class StrictPublicRegistrationDTO {

    private final Set<String> unexpectedFields = new LinkedHashSet<>();

    /**
     * 捕获未知请求字段
     *
     * @param name  字段名
     * @param value 字段值
     */
    @JsonAnySetter
    public void captureUnexpectedField(String name, Object value) {
        unexpectedFields.add(name);
    }

    /**
     * 判断是否存在未知请求字段
     *
     * @return 存在时返回 {@code true}
     */
    @JsonIgnore
    public boolean hasUnexpectedFields() {
        return !unexpectedFields.isEmpty();
    }
}
