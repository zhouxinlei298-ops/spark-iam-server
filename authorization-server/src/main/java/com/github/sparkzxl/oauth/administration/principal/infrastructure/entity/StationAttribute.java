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
 * 岗位属性
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-30
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_station_attribute")
@ApiModel(value = "StationAttribute对象", description = "岗位属性")
public class StationAttribute implements Serializable {

    private static final long serialVersionUID = -5723670805791576160L;
    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("岗位id")
    @TableField(value = "station_id")
    private Long stationId;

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
