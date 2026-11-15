package com.github.sparkzxl.oauth.administration.platform.application.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateTimeDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.*;
import lombok.experimental.Accessors;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * <p>
 * 模板配置字段VO对象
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
@ApiModel(value = "TemplateFieldVO", description = "模板配置字段VO对象")
public class TemplateFieldVO implements Serializable {

    private static final long serialVersionUID = 2694864173304841358L;
    @ApiModelProperty(value = "主键", example = "1")
    private Long id;

    @ApiModelProperty(value = "模版code")
    private String templateCode;

    @ApiModelProperty(value = "显示名称")
    private String displayName;

    @ApiModelProperty(value = "数据类型（TXT：文本，NUM：数字，MONEY：金额，FLOAT：浮点数，DATE：日期，DATE_TIME：时间，JSON: Json对象，JSON_LIST: Json数组）")
    private String fieldType;

    @ApiModelProperty(value = "数据类型（TXT：文本，NUM：数字，MONEY：金额，FLOAT：浮点数，DATE：日期，DATE_TIME：时间，JSON: Json对象，JSON_LIST: Json数组）")
    private String fieldTypeName;

    @ApiModelProperty(value = "字段code")
    private String fieldCode;

    @ApiModelProperty(value = "字段名称")
    private String fieldName;

    @ApiModelProperty(value = "默认值")
    private String defaultValue;

    @ApiModelProperty(value = "是否可见（0：不显示，1：显示）")
    private Boolean isVisible;

    @ApiModelProperty(value = "是否可见（0：不显示，1：显示）")
    private String isVisibleName;

    @ApiModelProperty("是否唯一字段（0：不是，1：是）")
    private Boolean isUnique;

    @ApiModelProperty("是否唯一字段（0：不是，1：是）")
    private String isUniqueName;

    @ApiModelProperty(value = "是否允许编辑（0：不允许，1：允许）")
    private Boolean allowEdit;

    @ApiModelProperty("是否允许编辑（0：不允许，1：允许）")
    private String allowEditName;

    @ApiModelProperty("是否允许为空（0：不允许，1：允许）")
    private Boolean allowNull;

    @ApiModelProperty("是否允许为空（0：不允许，1：允许）")
    private String allowNullName;

    @ApiModelProperty(value = "正则表达式校验")
    private String patternRegexp;

    @ApiModelProperty(value = "数据来源（DICT:字典）")
    private String dataSource;

    @ApiModelProperty(value = "创建人id", example = "1")
    private Long createdBy;

    @ApiModelProperty(value = "创建时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createdAt;

    @ApiModelProperty(value = "更新人id", example = "1")
    private Long updatedBy;

    @ApiModelProperty(value = "更新时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updatedAt;

    @ApiModelProperty(value = "租户id")
    private String tenantId;

    /**
     * 获取IsVisible名称。
     *
     * @return 字符串结果
     */
    public String getIsVisibleName() {
        return isVisible ? "是" : "否";
    }

    /**
     * 获取IsUnique名称。
     *
     * @return 字符串结果
     */
    public String getIsUniqueName() {
        return isUnique ? "是" : "否";
    }

    /**
     * 获取允许编辑名称。
     *
     * @return 字符串结果
     */
    public String getAllowEditName() {
        return allowEdit ? "是" : "否";
    }

    /**
     * 获取允许Null名称。
     *
     * @return 字符串结果
     */
    public String getAllowNullName() {
        return allowNull ? "是" : "否";
    }
}
