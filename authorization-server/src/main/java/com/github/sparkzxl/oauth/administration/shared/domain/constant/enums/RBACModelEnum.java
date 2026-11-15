package com.github.sparkzxl.oauth.administration.shared.domain.constant.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 权限模型枚举
 *
 * @author zhouxinlei
 * @since 2023-09-06 09:57:06
 */
@Getter
public enum RBACModelEnum {

    RBAC0("RBAC0", "RBAC0基本模型(用户-角色-权限模型)"),
    RBAC1("RBAC1", "角色分层模型(用户-组织-角色-权限模型)"),
    RBAC2("RBAC2", "角色限制模型(用户-组织-岗位-角色-权限模型)"),
    ;

    private final String code;
    private final String name;

    RBACModelEnum(String code, String name) {
        this.code = code;
        this.name = name;
    }

    public static RBACModelEnum getByCode(String code) {
        RBACModelEnum[] values = values();
        for (RBACModelEnum value : values) {
            if (StringUtils.equals(value.code, code)) {
                return value;
            }
        }
        return null;
    }
}
