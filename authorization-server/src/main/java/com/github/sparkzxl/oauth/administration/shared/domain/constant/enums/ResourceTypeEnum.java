package com.github.sparkzxl.oauth.administration.shared.domain.constant.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Objects;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * description：菜单资源类型枚举类
 *
 * @author charles.zhou
 * @since 2020/6/7 3:28 下午
 */
@Getter
@AllArgsConstructor
public enum ResourceTypeEnum {

    /**
     * 性别枚举
     */
    API("api", "API接口"),
    BUTTON("button", "按钮"),
    ;

    @EnumValue
    @JsonValue
    final String code;

    final String desc;

    public static String getDesc(String code) {
        for (ResourceTypeEnum ele : values()) {
            if (Objects.equals(ele.getCode(), code)) {
                return ele.getDesc();
            }
        }
        return null;
    }

}
