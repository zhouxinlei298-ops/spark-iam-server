package com.github.sparkzxl.oauth.administration.platform.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.github.sparkzxl.mybatis.enrich.EnrichField;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.EnrichConstant;

/**
 * <p>
 * 模板配置字段
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-04-18
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_template_field")
@ApiModel(value = "TemplateField对象", description = "模板配置字段")
public class TemplateField implements Serializable {

    private static final long serialVersionUID = 9198603620311204766L;
    @ApiModelProperty(value = "主键ID", example = "1")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty(value = "模版id")
    @TableField(value = "template_id")
    private String templateId;

    @ApiModelProperty(value = "模版code")
    @TableField(value = "template_code")
    private String templateCode;

    @ApiModelProperty("显示名称")
    @TableField("display_name")
    private String displayName;

    @ApiModelProperty("数据类型（TXT：文本，NUM：数字，MONEY：金额，FLOAT：浮点数，DATE：日期，DATE_TIME：时间，JSON: Json对象，JSON_LIST: Json数组）")
    @TableField("field_type")
    @EnrichField(ref = "fieldTypeName", loader = EnrichConstant.DICT_BEAN_NAME, dictType = "fieldType")
    private String fieldType;

    @ApiModelProperty("字段格式类型")
    @TableField(exist = false)
    private String fieldTypeName;

    @ApiModelProperty("字段code")
    @TableField("field_code")
    private String fieldCode;

    @ApiModelProperty("字段名称")
    @TableField("field_name")
    private String fieldName;

    @ApiModelProperty("默认值")
    @TableField("default_value")
    private String defaultValue;

    @ApiModelProperty("是否可见（0：不显示，1：显示）")
    @TableField("is_visible")
    private Boolean isVisible;

    @ApiModelProperty("是否唯一字段（0：不是，1：是）")
    @TableField("is_unique")
    private Boolean isUnique;

    @ApiModelProperty("是否允许编辑（0：不允许，1：允许）")
    @TableField("allow_edit")
    private Boolean allowEdit;

    @ApiModelProperty("是否允许为空（0：不允许，1：允许）")
    @TableField("allow_null")
    private Boolean allowNull;

    @ApiModelProperty("正则表达式校验")
    @TableField("pattern_regexp")
    private String patternRegexp;

    @ApiModelProperty("数据来源（DICT:字典）")
    @TableField("data_source")
    private String dataSource;

    @ApiModelProperty("删除状态（0：未删除，1：删除）")
    @TableField("is_delete")
    @TableLogic
    private Boolean isDelete;

    @ApiModelProperty("创建人id")
    @TableField(value = "created_by", fill = FieldFill.INSERT)
    private Long createdBy;

    @ApiModelProperty("创建时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @ApiModelProperty("更新人id")
    @TableField(value = "updated_by", fill = FieldFill.INSERT_UPDATE)
    private Long updatedBy;

    @ApiModelProperty("更新时间")
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @ApiModelProperty("租户id")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;
}
