package org.apollo.oauth.administration.shared.domain.model.common;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 查询条件类型
 *
 * @author zhouxinlei
 * @since 2022-04-21 09:33:48
 */
@Getter
@AllArgsConstructor
public enum ConditionTypeEnum {
    /**
     * 查询条件
     */
    EQ(1, "="),
    NEQ(2, "!="),
    IS_NULL(3, "IS NULL"),
    IN(4, "IN"),
    LIKE(5, "LIKE %{}%"),
    LIKE_LEFT(6, "LIKE %{}"),
    LIKE_RIGHT(7, "LIKE {}%"),
    GT(8, ">"),
    GE(9, ">="),
    LT(10, "<"),
    LE(11, "<="),
    JSON_SEARCH(12, "JSON_SEARCH"),

    ;

    private final Integer id;
    private final String keyword;

    public static ConditionTypeEnum convert(int id) {
        ConditionTypeEnum[] conditionTypeEnums = values();
        for (ConditionTypeEnum conditionTypeEnum : conditionTypeEnums) {
            if (conditionTypeEnum.getId().equals(id)) {
                return conditionTypeEnum;
            }
        }
        throw new IllegalArgumentException("查询条件类型[".concat(String.valueOf(id)).concat("]输入不合法"));
    }

    public String getSqlSegment() {
        return this.keyword;
    }
}
