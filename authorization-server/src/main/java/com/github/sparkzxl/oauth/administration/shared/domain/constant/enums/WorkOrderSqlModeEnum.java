package com.github.sparkzxl.oauth.administration.shared.domain.constant.enums;

import java.util.Objects;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 工单排序SqlMode枚举。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Getter
@AllArgsConstructor
public enum WorkOrderSqlModeEnum {

    STRUCTURED("STRUCTURED", "结构化生成"),
    CUSTOM("CUSTOM", "自定义模板"),
    QUERY_DRIVEN("QUERY_DRIVEN", "查询驱动");

    final String code;
    final String desc;

    public static String getValue(String code) {
        for (WorkOrderSqlModeEnum ele : values()) {
            if (Objects.equals(ele.getCode(), code)) {
                return ele.getDesc();
            }
        }
        return null;
    }

    public static WorkOrderSqlModeEnum getEnum(String code) {
        for (WorkOrderSqlModeEnum ele : values()) {
            if (Objects.equals(ele.getCode(), code)) {
                return ele;
            }
        }
        return null;
    }
}
