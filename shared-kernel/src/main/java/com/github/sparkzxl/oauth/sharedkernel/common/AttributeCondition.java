package com.github.sparkzxl.oauth.sharedkernel.common;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 扩展属性查询条件。
 *
 * <p>字段语义：{@code fieldCode} 属性编码；{@code dataType} 数据类型；
 * {@code condition} 条件类型（见 {@link ConditionTypeEnum}）；{@code actualValue} 实际值；
 * {@code dataKey} JSON 查询键。
 *
 * @author zhouxinlei
 * @since 2026-10-16
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AttributeCondition implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 字段 code。 */
    private String fieldCode;
    /** 数据类型。 */
    private String dataType;
    /** 条件类型。 */
    private Integer condition;
    /** 实际值。 */
    private String actualValue;
    /** JSON 查询键。 */
    private String dataKey;
}
