package com.github.sparkzxl.oauth.administration.shared.contract.application;

import lombok.Getter;

import java.util.Objects;

/**
 * 应用类型枚举。
 *
 * @author zhouxinlei
 * @since 2024-05-24 11:40:17
 */
@Getter
public enum AppTypeEnum {

    SERVER("server", "服务端应用"),
    PC("pc", "PC网页应用"),
    APP("app", "手机应用"),
    WAP("wap", "手机网页应用"),
    ;

    final String code;

    final String desc;

    AppTypeEnum(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static String getDesc(String code) {
        for (AppTypeEnum ele : values()) {
            if (Objects.equals(ele.getCode(), code)) {
                return ele.getDesc();
            }
        }
        return null;
    }
}
