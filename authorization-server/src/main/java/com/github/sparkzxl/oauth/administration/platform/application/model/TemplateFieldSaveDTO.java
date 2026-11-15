package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 模板配置字段保存对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-04-18
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "TemplateFieldSaveDTO", description = "模板配置字段保存对象")
public class TemplateFieldSaveDTO implements Serializable {

    private static final long serialVersionUID = 5451633844913864123L;
    @ApiModelProperty(value = "主键", example = "1")
    private Long id;

    @ApiModelProperty(value = "模版code")
    private String templateCode;

    @ApiModelProperty(value = "显示名称")
    private String displayName;

    @ApiModelProperty(value = "数据类型（TXT：文本，NUM：数字，MONEY：金额，FLOAT：浮点数，DATE：日期，DATE_TIME：时间，JSON: Json对象，JSON_LIST: Json数组）")
    private String fieldType;

    @ApiModelProperty(value = "字段code")
    private String fieldCode;

    @ApiModelProperty(value = "字段名称")
    private String fieldName;

    @ApiModelProperty(value = "默认值")
    private String defaultValue;

    @ApiModelProperty(value = "是否可见（0：不显示，1：显示）")
    private Boolean isVisible;

    @ApiModelProperty("是否唯一字段（0：不是，1：是）")
    private Boolean isUnique;

    @ApiModelProperty(value = "是否允许编辑（0：不允许，1：允许）")
    private Boolean allowEdit;

    @ApiModelProperty("是否允许为空（0：不允许，1：允许）")
    private Boolean allowNull;

    @ApiModelProperty(value = "正则表达式校验")
    private String patternRegexp;

    @ApiModelProperty(value = "数据来源（DICT:字典）")
    private String dataSource;

}
