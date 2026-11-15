package com.github.sparkzxl.oauth.administration.principal.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.*;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 角色属性
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-29
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_role_attribute")
@ApiModel(value = "RoleAttribute对象", description = "角色属性")
public class RoleAttribute implements Serializable {

    private static final long serialVersionUID = -8369596717483476340L;
    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("角色id")
    @TableField(value = "role_id")
    private Long roleId;

    @ApiModelProperty("字段格式类型")
    @TableField(value = "field_type")
    private String fieldType;

    @ApiModelProperty("字段code")
    @TableField(value = "field_code")
    private String fieldCode;

    @ApiModelProperty("字段名称")
    @TableField(value = "field_name")
    private String fieldName;

    @ApiModelProperty("属性值")
    @TableField(value = "field_value")
    private String fieldValue;

    @ApiModelProperty("创建时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @ApiModelProperty("创建人id")
    @TableField(value = "created_by", fill = FieldFill.INSERT)
    private Long createdBy;

    @ApiModelProperty("更新时间")
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @ApiModelProperty("更新人id")
    @TableField(value = "updated_by", fill = FieldFill.INSERT_UPDATE)
    private Long updatedBy;

    @ApiModelProperty("租户id")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;
}
