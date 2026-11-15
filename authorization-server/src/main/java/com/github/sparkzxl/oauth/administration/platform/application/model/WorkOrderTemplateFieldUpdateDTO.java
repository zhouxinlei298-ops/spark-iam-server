package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 工单模板更新对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-01-10 14:48:20
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "WorkOrderTemplateFieldUpdateDTO", description = "工单模板更新对象")
public class WorkOrderTemplateFieldUpdateDTO implements Serializable {

    private static final long serialVersionUID = 8163141095432245903L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "工单模板ID", example = "1")
    private Long templateId;

    @ApiModelProperty(value = "字段key")
    private String fieldCode;

    @ApiModelProperty(value = "字段名称")
    private String fieldName;

    @ApiModelProperty(value = "字段角色: WHERE-条件, SET-更新值, COLUMN-插入列")
    private String fieldRole;

    @ApiModelProperty(value = "字段值类型: STRING, NUMBER, DATE")
    private String fieldValueType;

    @ApiModelProperty(value = "条件模板: 如 project_code IN ({values})、status = {value}")
    private String conditionTemplate;

    @ApiModelProperty(value = "排序序号")
    private Integer sortOrder;

    @ApiModelProperty(value = "默认值")
    private String defaultValue;

    @ApiModelProperty(value = "是否必填")
    private Boolean isRequired;

    @ApiModelProperty(value = "状态 0禁用,1启用")
    private Boolean status;

}
