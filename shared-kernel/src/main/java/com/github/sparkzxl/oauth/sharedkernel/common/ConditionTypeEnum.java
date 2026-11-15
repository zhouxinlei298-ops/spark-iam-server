package com.github.sparkzxl.oauth.sharedkernel.common;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 扩展属性查询条件类型。
 *
 * @author zhouxinlei
 * @since 2026-10-16
 */
@Getter
@AllArgsConstructor
public enum ConditionTypeEnum {
    /** 等于。 */
    EQ(1, "="),
    /** 不等于。 */
    NEQ(2, "!="),
    /** 字段为空。 */
    IS_NULL(3, "IS NULL"),
    /** in。 */
    IN(4, "IN"),
    /** 模糊。 */
    LIKE(5, "LIKE %{}%"),
    /** 前模糊。 */
    LIKE_LEFT(6, "LIKE %{}"),
    /** 后模糊。 */
    LIKE_RIGHT(7, "LIKE {}%"),
    /** 大于。 */
    GT(8, ">"),
    /** 大于等于。 */
    GE(9, ">="),
    /** 小于。 */
    LT(10, "<"),
    /** 小于等于。 */
    LE(11, "<="),
    /** JSON 数组搜索。 */
    JSON_SEARCH(12, "JSON_SEARCH"),
    ;

    private final Integer id;
    private final String keyword;

    /**
     * 按条件类型 ID 解析枚举。
     *
     * @param id 条件类型 ID
     * @return 条件类型枚举
     */
    public static ConditionTypeEnum convert(int id) {
        ConditionTypeEnum[] conditionTypeEnums = values();
        for (ConditionTypeEnum conditionTypeEnum : conditionTypeEnums) {
            if (conditionTypeEnum.getId().equals(id)) {
                return conditionTypeEnum;
            }
        }
        throw new IllegalArgumentException(
                "查询条件类型[".concat(String.valueOf(id)).concat("]输入不合法"));
    }

    /**
     * 获取 SQL 片段。
     *
     * @return SQL 片段
     */
    public String getSqlSegment() {
        return this.keyword;
    }
}
