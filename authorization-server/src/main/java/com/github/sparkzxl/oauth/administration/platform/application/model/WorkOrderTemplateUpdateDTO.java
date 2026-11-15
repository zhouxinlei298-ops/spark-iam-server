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
 * @since 2025-05-29
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "WorkOrderTemplateUpdateDTO", description = "工单模板更新对象")
public class WorkOrderTemplateUpdateDTO implements Serializable {

    private static final long serialVersionUID = 4944361798001249273L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "模板编码")
    private String code;

    @ApiModelProperty(value = "模板名称")
    private String name;

    @ApiModelProperty(value = "模板内容")
    private String content;

    @ApiModelProperty(value = "操作类型: DELETE, UPDATE, INSERT")
    private String operationType;

    @ApiModelProperty(value = "目标表名（结构化模式使用）")
    private String tableName;

    @ApiModelProperty(value = "SQL模式: STRUCTURED-结构化生成, CUSTOM-自定义模板")
    private String sqlMode;

    @ApiModelProperty(value = "前置查询SQL模板（可选），仅CUSTOM模式使用")
    private String preQuerySql;

    @ApiModelProperty(value = "状态 0禁用,1启用")
    private Boolean status;

}
