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
 * 自增序列
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("auto_segment_sequence")
@ApiModel(value = "AutoSegmentSequence对象", description = "自增序列")
public class AutoSegmentSequence implements Serializable {

    private static final long serialVersionUID = 329779964100228540L;
    @ApiModelProperty(value = "主键ID", example = "1")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty(value = "类型")
    @TableField(value = "type")
    private String type;

    @ApiModelProperty("当前id值")
    @TableField(value = "max_id")
    private Long maxId;

    @ApiModelProperty("步长")
    @TableField(value = "step")
    private Integer step;

    @ApiModelProperty("描述")
    @TableField(value = "description")
    private String description;

    @ApiModelProperty("创建时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @ApiModelProperty("更新时间")
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;


}
