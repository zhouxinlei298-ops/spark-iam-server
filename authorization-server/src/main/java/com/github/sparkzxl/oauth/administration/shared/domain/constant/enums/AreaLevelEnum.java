package com.github.sparkzxl.oauth.administration.shared.domain.constant.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 地区Level枚举。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@AllArgsConstructor
@Getter
public enum AreaLevelEnum {

    NATION(0, "国家"),
    PROVINCE(1, "省份/直辖市"),
    CITY(2, "地市"),
    DISTRICT(3, "区/县"),
    STREET(4, "街道/乡镇"),
    VILLAGE(5, "村"),
    ;
    private final Integer code;
    private final String desc;

    public static AreaLevelEnum get(Integer code) {
        for (AreaLevelEnum value : values()) {
            if (value.getCode().equals(code)) {
                return value;
            }
        }
        return null;
    }
}
