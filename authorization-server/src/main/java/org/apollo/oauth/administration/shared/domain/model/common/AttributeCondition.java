package org.apollo.oauth.administration.shared.domain.model.common;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.Data;

/**
 * 属性条件。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Data
@ApiModel(value = "AttributeCondition", description = "属性查询条件")
public class AttributeCondition implements Serializable {

    private static final long serialVersionUID = -838524718604114772L;
    @ApiModelProperty("字段code")
    private String fieldCode;

    @ApiModelProperty(value = "数据类型（TXT：文本，NUM：数字，MONEY：金额，FLOAT：浮点数，DATE：日期，DATE_TIME：时间，JSON：Json对象，JSON_LIST：Json数组）")
    private String dataType;

    @ApiModelProperty(value = "条件类型（1：等于，2：不等于，3：字段为空，4：in，5：模糊，6：前模糊，7：后模糊，8：大于，9：大于等于，10：小于，11：小于等于，12：json数组搜索）", example = "1")
    private Integer condition;

    @ApiModelProperty(value = "实际值")
    private String actualValue;

    @ApiModelProperty(value = "json查询key")
    private String dataKey;
}
