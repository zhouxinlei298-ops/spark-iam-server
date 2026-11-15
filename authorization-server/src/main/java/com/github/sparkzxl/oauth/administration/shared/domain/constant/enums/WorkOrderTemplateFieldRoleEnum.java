package com.github.sparkzxl.oauth.administration.shared.domain.constant.enums;

import java.util.Objects;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 工单排序模板字段角色枚举。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Getter
@AllArgsConstructor
public enum WorkOrderTemplateFieldRoleEnum {

    WHERE("WHERE", "条件字段"),
    SET("SET", "更新字段"),
    COLUMN("COLUMN", "插入字段");

    final String code;
    final String desc;

    public static String getValue(String code) {
        for (WorkOrderTemplateFieldRoleEnum ele : values()) {
            if (Objects.equals(ele.getCode(), code)) {
                return ele.getDesc();
            }
        }
        return null;
    }

    public static WorkOrderTemplateFieldRoleEnum getEnum(String code) {
        for (WorkOrderTemplateFieldRoleEnum ele : values()) {
            if (Objects.equals(ele.getCode(), code)) {
                return ele;
            }
        }
        return null;
    }
}
