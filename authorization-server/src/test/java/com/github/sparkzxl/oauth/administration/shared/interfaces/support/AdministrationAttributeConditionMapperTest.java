package com.github.sparkzxl.oauth.administration.shared.interfaces.support;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import com.github.sparkzxl.integration.admin.api.shared.query.AttributeCondition;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AdministrationAttributeConditionMapperTest {
    @Test
    void allWireFieldsCrossTheAdapterBoundaryAndMutableListsAreCopied() {
        AttributeCondition condition = AttributeCondition.builder()
                .fieldCode("registrationType").dataType("string")
                .condition(AttributeCondition.CONDITION_EQUALS).actualValue("enterprise")
                .dataKey("$.registrationType").build();
        List<AttributeCondition> input = new ArrayList<>(Arrays.asList(condition, null));
        List<com.github.sparkzxl.oauth.sharedkernel.common.AttributeCondition> mapped =
                AdministrationAttributeConditionMapper.toDomain(input);
        assertEquals(2, mapped.size());
        assertEquals(condition.getFieldCode(), mapped.get(0).getFieldCode());
        assertEquals(condition.getDataType(), mapped.get(0).getDataType());
        assertEquals(condition.getCondition(), mapped.get(0).getCondition());
        assertEquals(condition.getActualValue(), mapped.get(0).getActualValue());
        assertEquals(condition.getDataKey(), mapped.get(0).getDataKey());
        assertNull(mapped.get(1));
        input.clear();
        assertEquals(2, mapped.size());
    }

    @Test
    void nullConditionListRemainsNullAndSdkSummaryRedactsActualValue() {
        assertNull(AdministrationAttributeConditionMapper.toDomain(null));
        assertFalse(AttributeCondition.equalTo("idNumber", "secret").toString().contains("secret"));
    }
}
