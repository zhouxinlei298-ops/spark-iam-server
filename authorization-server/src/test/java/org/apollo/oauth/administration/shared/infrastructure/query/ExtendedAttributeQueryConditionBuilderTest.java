package org.apollo.oauth.administration.shared.infrastructure.query;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.apollo.oauth.administration.shared.domain.model.common.AttributeCondition;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * Extended属性查询条件构建器测试。
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
class ExtendedAttributeQueryConditionBuilderTest {

    @Test
    void buildsIsNullConditionWithoutActualValue() {
        AttributeCondition condition = new AttributeCondition();
        condition.setFieldCode("department");
        condition.setCondition(3);

        QueryWrapper<Object> wrapper = ExtendedAttributeQueryConditionBuilder
                .append(new QueryWrapper<>(), condition);

        assertThat(wrapper.getSqlSegment())
                .contains("field_code = #{")
                .contains("field_value IS NULL");
    }

    @Test
    void rejectsAmbiguousIsNullCondition() {
        AttributeCondition condition = new AttributeCondition();
        condition.setFieldCode("department");
        condition.setCondition(3);
        condition.setActualValue("ignored");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> ExtendedAttributeQueryConditionBuilder.append(new QueryWrapper<>(), condition))
                .withMessage("IS_NULL attribute condition does not accept an actual value");
    }

    @Test
    void buildsParameterizedJsonSearch() {
        AttributeCondition condition = new AttributeCondition();
        condition.setFieldCode("metadata");
        condition.setCondition(12);
        condition.setDataKey("level");
        condition.setActualValue("5%' OR '1'='1");

        QueryWrapper<Object> wrapper = ExtendedAttributeQueryConditionBuilder
                .append(new QueryWrapper<>(), condition);

        assertThat(wrapper.getSqlSegment())
                .contains("field_value IS NOT NULL AND field_value LIKE #{")
                .doesNotContain("OR '1'='1");
        assertThat(wrapper.getParamNameValuePairs())
                .containsValue("%\"level\":\"5\\%' OR '1'='1\"%")
                .containsValue("\\");
    }

    @Test
    void rejectsBlankActualValueForRequiredCondition() {
        AttributeCondition condition = new AttributeCondition();
        condition.setFieldCode("department");
        condition.setCondition(1);
        condition.setActualValue(" ");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> ExtendedAttributeQueryConditionBuilder.validate(
                        java.util.Collections.singletonList(condition)))
                .withMessage("Attribute query condition [EQ] requires an actual value");
    }
}
