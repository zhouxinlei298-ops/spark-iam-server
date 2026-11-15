package com.github.sparkzxl.oauth.administration.platform.domain.model;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Objects;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 短信平台渠道枚举
 *
 * @author zhouxinlei
 * @since 2024-05-24 11:40:17
 */
@AllArgsConstructor
@Getter
public enum SmsPlatformEnum {

    /**
     * 应用类型枚举
     */
    NATIVE("native", "原生渠道"),
    TRANSIT("transit", "中转渠道"),
    ;

    @EnumValue
    @JsonValue
    final String code;

    final String desc;

    public static String getDesc(String code) {
        for (SmsPlatformEnum ele : values()) {
            if (Objects.equals(ele.getCode(), code)) {
                return ele.getDesc();
            }
        }
        return null;
    }


}
