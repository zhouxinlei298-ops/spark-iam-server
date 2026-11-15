package com.github.sparkzxl.oauth.administration.shared.domain.constant.enums;

import lombok.Getter;

/**
 * 用户关联类型
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-01-07 09:20
 */
@Getter
public enum RelationTypeEnum {
    ROLE("role", "角色"),
    STATION("station", "岗位"),
    ENTERPRISE("enterprise", "企业"),

    ;

    private final String code;
    private final String desc;

    RelationTypeEnum(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }
}
