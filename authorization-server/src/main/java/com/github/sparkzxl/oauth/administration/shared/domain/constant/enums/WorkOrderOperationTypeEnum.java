package com.github.sparkzxl.oauth.administration.shared.domain.constant.enums;

import java.util.Objects;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 工单排序Operation类型枚举。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Getter
@AllArgsConstructor
public enum WorkOrderOperationTypeEnum {

    DELETE("DELETE", "删除"),
    UPDATE("UPDATE", "更新"),
    INSERT("INSERT", "新增");

    final String code;
    final String desc;

    public static String getValue(String code) {
        for (WorkOrderOperationTypeEnum ele : values()) {
            if (Objects.equals(ele.getCode(), code)) {
                return ele.getDesc();
            }
        }
        return null;
    }

    public static WorkOrderOperationTypeEnum getEnum(String code) {
        for (WorkOrderOperationTypeEnum ele : values()) {
            if (Objects.equals(ele.getCode(), code)) {
                return ele;
            }
        }
        return null;
    }
}
