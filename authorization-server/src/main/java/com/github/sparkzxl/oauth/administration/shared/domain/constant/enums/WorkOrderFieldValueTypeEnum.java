package com.github.sparkzxl.oauth.administration.shared.domain.constant.enums;

import java.util.Objects;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 工单排序字段值类型枚举。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Getter
@AllArgsConstructor
public enum WorkOrderFieldValueTypeEnum {

    STRING("STRING", "字符串"),
    NUMBER("NUMBER", "数字"),
    DATE("DATE", "日期");

    final String code;
    final String desc;

    public static String getValue(String code) {
        for (WorkOrderFieldValueTypeEnum ele : values()) {
            if (Objects.equals(ele.getCode(), code)) {
                return ele.getDesc();
            }
        }
        return null;
    }

    public static WorkOrderFieldValueTypeEnum getEnum(String code) {
        for (WorkOrderFieldValueTypeEnum ele : values()) {
            if (Objects.equals(ele.getCode(), code)) {
                return ele;
            }
        }
        return null;
    }
}
