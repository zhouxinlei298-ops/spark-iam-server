package org.apollo.oauth.administration.shared.interfaces.support;

import java.util.List;
import java.util.stream.Collectors;
import org.apollo.integration.admin.api.shared.query.AttributeCondition;

/**
 * SDK 查询条件到服务端扩展属性条件的显式转换。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
public final class AdministrationAttributeConditionMapper {
    private AdministrationAttributeConditionMapper() { }

    public static List<org.apollo.oauth.sharedkernel.common.AttributeCondition> toDomain(List<AttributeCondition> conditions) {
        if (conditions == null) {
            return null;
        }
        return conditions.stream().map(AdministrationAttributeConditionMapper::toDomain)
                .collect(Collectors.toList());
    }

    private static org.apollo.oauth.sharedkernel.common.AttributeCondition toDomain(AttributeCondition condition) {
        if (condition == null) {
            return null;
        }
        org.apollo.oauth.sharedkernel.common.AttributeCondition result = new org.apollo.oauth.sharedkernel.common.AttributeCondition();
        result.setFieldCode(condition.getFieldCode());
        result.setDataType(condition.getDataType());
        result.setCondition(condition.getCondition());
        result.setActualValue(condition.getActualValue());
        result.setDataKey(condition.getDataKey());
        return result;
    }
}
