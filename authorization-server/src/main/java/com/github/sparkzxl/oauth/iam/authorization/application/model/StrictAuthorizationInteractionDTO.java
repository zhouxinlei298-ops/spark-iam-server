package com.github.sparkzxl.oauth.iam.authorization.application.model;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Strict授权交互请求参数。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
public abstract class StrictAuthorizationInteractionDTO {

    private final Set<String> unexpectedFields = new LinkedHashSet<>();

    /**
     * 新增未知字段。
     *
     * @param name  名称参数
     * @param value 值参数
     */
    @JsonAnySetter
    public void addUnexpectedField(String name, Object value) {
        unexpectedFields.add(name);
    }

    /**
     * 判断是否存在未知字段。
     *
     * @return 是否成功
     */
    @JsonIgnore
    public boolean hasUnexpectedFields() {
        return !unexpectedFields.isEmpty();
    }
}
