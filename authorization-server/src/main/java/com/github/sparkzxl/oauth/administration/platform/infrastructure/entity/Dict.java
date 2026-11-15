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
 * 字典项
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-01-26
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_dict")
@ApiModel(value = "Dict对象", description = "字典项")
public class Dict implements Serializable {

    private static final long serialVersionUID = -1406590635495268633L;
    @ApiModelProperty("主键")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("父级id")
    @TableField("parent_id")
    private String parentId;

    @ApiModelProperty("字典类别")
    @TableField("data_type")
    private String dataType;

    @ApiModelProperty("数据标签，多个标签|分割")
    @TableField("data_tags")
    private String dataTags;

    @ApiModelProperty("数据编码")
    @TableField("data_code")
    private String dataCode;

    @ApiModelProperty("数据名称")
    @TableField("data_name")
    private String dataName;

    @ApiModelProperty("数据值")
    @TableField("data_value")
    private String dataValue;

    @ApiModelProperty("通用标准代码")
    @TableField("universal_standard_code")
    private String universalStandardCode;

    @ApiModelProperty("备注")
    @TableField("remark")
    private String remark;

    @ApiModelProperty("排序")
    @TableField("sort")
    private Integer sort;

    @ApiModelProperty("状态（0：禁用，1：启用）")
    @TableField("status")
    private Boolean status;

    @ApiModelProperty("删除状态（0：未删除，1：删除）")
    @TableField("is_delete")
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
