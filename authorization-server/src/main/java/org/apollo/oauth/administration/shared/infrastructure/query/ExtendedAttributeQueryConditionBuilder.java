package org.apollo.oauth.administration.shared.infrastructure.query;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import java.util.Arrays;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.shared.domain.model.common.AttributeCondition;
import org.apollo.oauth.administration.shared.domain.model.common.ConditionTypeEnum;

/**
 * Extended属性查询条件构建器。
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
public final class ExtendedAttributeQueryConditionBuilder {

    private static final String FIELD_CODE = "field_code";
    private static final String FIELD_VALUE = "field_value";

    private ExtendedAttributeQueryConditionBuilder() {
    }

    /**
     * 校验。
     *
     * @param conditions 条件参数
     */
    public static void validate(List<AttributeCondition> conditions) {
        if (conditions == null || conditions.isEmpty()) {
            return;
        }
        for (AttributeCondition condition : conditions) {
            validate(condition);
        }
    }

    /**
     * 追加。
     *
     * @param queryWrapper 查询Wrapper参数
     * @param condition    条件参数
     * @return 处理结果
     */
    public static <T> QueryWrapper<T> append(QueryWrapper<T> queryWrapper,
                                             AttributeCondition condition) {
        validate(condition);

        ConditionTypeEnum conditionType = ConditionTypeEnum.convert(condition.getCondition());
        queryWrapper.eq(FIELD_CODE, condition.getFieldCode());

        if (conditionType == ConditionTypeEnum.IS_NULL) {
            queryWrapper.isNull(FIELD_VALUE);
            return queryWrapper;
        }

        String actualValue = condition.getActualValue();
        switch (conditionType) {
            case EQ:
                queryWrapper.eq(FIELD_VALUE, actualValue);
                break;
            case NEQ:
                queryWrapper.ne(FIELD_VALUE, actualValue);
                break;
            case IN:
                queryWrapper.in(FIELD_VALUE, splitInValues(actualValue));
                break;
            case LIKE:
                queryWrapper.like(FIELD_VALUE, actualValue);
                break;
            case LIKE_LEFT:
                queryWrapper.likeLeft(FIELD_VALUE, actualValue);
                break;
            case LIKE_RIGHT:
                queryWrapper.likeRight(FIELD_VALUE, actualValue);
                break;
            case GT:
                queryWrapper.gt(FIELD_VALUE, actualValue);
                break;
            case GE:
                queryWrapper.ge(FIELD_VALUE, actualValue);
                break;
            case LT:
                queryWrapper.lt(FIELD_VALUE, actualValue);
                break;
            case LE:
                queryWrapper.le(FIELD_VALUE, actualValue);
                break;
            case JSON_SEARCH:
                appendJsonSearch(queryWrapper, condition);
                break;
            default:
                throw new IllegalArgumentException(
                        "Unsupported attribute query condition [" + conditionType.name() + "]");
        }
        return queryWrapper;
    }

    private static void validate(AttributeCondition condition) {
        if (condition == null) {
            throw new IllegalArgumentException("Attribute query condition must not be null");
        }
        if (StringUtils.isBlank(condition.getFieldCode())) {
            throw new IllegalArgumentException("Attribute query field code must not be blank");
        }
        if (condition.getCondition() == null) {
            throw new IllegalArgumentException("Attribute query condition type must not be null");
        }

        ConditionTypeEnum conditionType = ConditionTypeEnum.convert(condition.getCondition());
        if (conditionType == ConditionTypeEnum.IS_NULL) {
            if (StringUtils.isNotBlank(condition.getActualValue())) {
                throw new IllegalArgumentException(
                        "IS_NULL attribute condition does not accept an actual value");
            }
            return;
        }

        if (StringUtils.isBlank(condition.getActualValue())) {
            throw new IllegalArgumentException(
                    "Attribute query condition [" + conditionType.name()
                            + "] requires an actual value");
        }
        if (conditionType == ConditionTypeEnum.JSON_SEARCH
                && StringUtils.isBlank(condition.getDataKey())) {
            throw new IllegalArgumentException("JSON attribute query key must not be blank");
        }
    }

    private static <T> void appendJsonSearch(QueryWrapper<T> queryWrapper,
                                             AttributeCondition condition) {
        String pattern = "%\"" + escapeLike(condition.getDataKey()) + "\":\""
                + escapeLike(condition.getActualValue()) + "\"%";
        queryWrapper.apply(
                "field_value IS NOT NULL AND field_value LIKE {0} ESCAPE {1}",
                pattern,
                "\\");
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }

    private static List<String> splitInValues(String actualValue) {
        String[] values = StringUtils.split(actualValue, ',');
        if (values == null || values.length == 0) {
            throw new IllegalArgumentException("IN attribute condition requires at least one value");
        }
        for (String value : values) {
            if (StringUtils.isBlank(value)) {
                throw new IllegalArgumentException("IN attribute condition contains a blank value");
            }
        }
        return Arrays.asList(values);
    }
}
