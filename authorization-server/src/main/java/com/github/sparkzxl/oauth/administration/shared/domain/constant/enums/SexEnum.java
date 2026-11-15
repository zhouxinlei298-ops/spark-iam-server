package com.github.sparkzxl.oauth.administration.shared.domain.constant.enums;

import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 性别枚举类
 *
 * @author zhouxinlei
 * @since 2023-04-18 16:18:20
 */
@Getter
@AllArgsConstructor
public enum SexEnum {

    /**
     * 性别枚举
     */
    MAN(1, "男"),
    WOMAN(2, "女"),
    NONE(0, "未知");

    @JsonValue
    final Integer code;

    final String desc;

    public static String getValue(int code) {
        for (SexEnum ele : values()) {
            if (ele.getCode() == code) {
                return ele.getDesc();
            }
        }
        return null;
    }

    public static SexEnum getEnum(int code) {
        for (SexEnum ele : values()) {
            if (ele.getCode() == code) {
                return ele;
            }
        }
        return null;
    }

    public static SexEnum getEnum(String desc) {
        for (SexEnum ele : values()) {
            if (ele.getDesc().equals(desc)) {
                return ele;
            }
        }
        return null;
    }

}
