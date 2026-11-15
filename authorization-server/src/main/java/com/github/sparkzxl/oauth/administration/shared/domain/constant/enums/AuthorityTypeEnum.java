package com.github.sparkzxl.oauth.administration.shared.domain.constant.enums;

/**
 * 权限类型枚举
 *
 * @author zhouxinlei
 * @since 2021-07-20 10:26
 */
public enum AuthorityTypeEnum {
    MENU,
    RESOURCE,
    OTHER,
    ;

    /**
     * 根据名称获取枚举信息
     *
     * @param name 名称
     * @return AuthorityTypeEnum
     */
    public static AuthorityTypeEnum fromName(String name) {
        for (AuthorityTypeEnum type : values()) {
            if (type.name().equals(name)) {
                return type;
            }
        }
        return OTHER;
    }
}
