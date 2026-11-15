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
 * 地区表
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_area")
@ApiModel(value = "Area对象", description = "地区表")
public class Area implements Serializable {

    private static final long serialVersionUID = -2068281220452430994L;
    @ApiModelProperty(value = "主键ID", example = "1")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("行政区划编码")
    @TableField("value")
    private String value;

    @ApiModelProperty("行政区划名称")
    @TableField("label")
    private String label;

    @ApiModelProperty("上级行政区划编码")
    @TableField("pid")
    private String pid;

    @ApiModelProperty("行政区划级别 0:国家 1:省份/直辖市 2:地市 3:区/县 4:街道/乡镇 5:村")
    @TableField("level_")
    private Integer level;

    @ApiModelProperty("标准行政区划编码(12位)")
    @TableField("universal_standard_code")
    private String universalStandardCode;

    @ApiModelProperty("排序")
    @TableField("sort")
    private Integer sort;

    @ApiModelProperty("是否过期（0：未过期，1：已过期）")
    @TableField("is_expire")
    private Integer isExpire;

    @ApiModelProperty("是否自定义（0：国标，1：自定义）")
    @TableField("is_custom")
    private Integer isCustom;

    @ApiModelProperty("状态 0禁用,1启用")
    @TableField("status")
    private Boolean status;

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
    @TableField("updated_at")
    private LocalDateTime updatedAt;

}
