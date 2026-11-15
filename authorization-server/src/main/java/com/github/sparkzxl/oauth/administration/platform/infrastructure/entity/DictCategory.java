package com.github.sparkzxl.oauth.administration.platform.infrastructure.entity;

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
 * 数据字典类别
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-01-26
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_dict_category")
@ApiModel(value = "DictCategory对象", description = "数据字典类别")
public class DictCategory implements Serializable {

    private static final long serialVersionUID = 533129112419461710L;
    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("类型：(system:系统配置,business:业务配置)")
    @TableField(value = "type")
    private String type;

    @ApiModelProperty("编码")
    @TableField(value = "code")
    private String code;

    @ApiModelProperty("名称")
    @TableField(value = "name")
    private String name;

    @ApiModelProperty("描述")
    @TableField(value = "describe_")
    private String describe;

    @ApiModelProperty("状态 0禁用,1启用")
    @TableField(value = "status")
    private Boolean status;

    @ApiModelProperty("删除状态（0：未删除，1：删除）")
    @TableField(value = "is_delete")
    @TableLogic
    private Boolean isDelete;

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
}
