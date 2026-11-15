package com.github.sparkzxl.oauth.administration.shared.domain.model.bo;

import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.Data;

/**
 * 自定义属性信息
 *
 * @author zhouxinlei
 * @since 2023-05-03 11:35:17
 */
@Data
public class CustomProductField implements Serializable {

    private static final long serialVersionUID = 7002457879955040234L;
    @ApiModelProperty("数据类型（TXT：文本，NUM：数字，MONEY：金额，FLOAT：浮点数，DATE：日期，DATE_TIME：时间，JSON: Json对象，JSON_LIST: Json数组）")
    private String fieldType;

    @ApiModelProperty("字段code")
    private String fieldCode;

    @ApiModelProperty("字段名称")
    private String fieldName;

    @ApiModelProperty("实际值")
    private String actualValue;

}
