package com.github.sparkzxl.integration.admin.api.shared.query;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 扩展属性查询条件；协议中立值对象，不依赖服务端 shared-kernel。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AttributeCondition implements Serializable {
    private static final long serialVersionUID = 1L;
    /** 服务端现有扩展属性条件编码：等于。 */
    public static final int CONDITION_EQUALS = 1;
    private String fieldCode;
    private String dataType;
    private Integer condition;
    private String actualValue;
    private String dataKey;

    /** 构造字段等值条件。 */
    public static AttributeCondition equalTo(String fieldCode, String actualValue) {
        return AttributeCondition.builder()
                .fieldCode(fieldCode)
                .condition(CONDITION_EQUALS)
                .actualValue(actualValue)
                .build();
    }

    @Override
    public String toString() {
        return "AttributeCondition{fieldCode='" + fieldCode + "', dataType='" + dataType
                + "', condition=" + condition + ", actualValue=***, dataKey='" + dataKey + "'}";
    }
}
