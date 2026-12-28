package com.github.sparkzxl.oauth.administration.principal.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.github.sparkzxl.mybatis.enrich.EnrichField;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.EnrichConstant;

/**
 * <p>
 * 组织
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_organization")
@ApiModel(value = "Organization对象", description = "组织")
public class Organization implements Serializable {

    private static final long serialVersionUID = 8987550123535909238L;
    @ApiModelProperty(value = "主键ID", example = "1")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("名称")
    @TableField("label")
    private String label;

    @ApiModelProperty("简称")
    @TableField("abbreviation")
    private String abbreviation;

    @ApiModelProperty(value = "组织类型")
    @TableField("organization_type")
    private String organizationType;

    @ApiModelProperty(value = "组织类型名称")
    @TableField(exist = false)
    @EnrichField(bindKey = "organizationType", loader = EnrichConstant.ORGANIZATION_GROUP_BEAN_NAME)
    private String organizationTypeName;

    @ApiModelProperty("parentId")
    @TableField("parent_id")
    @EnrichField(ref = "parentName", loader = EnrichConstant.ORGANIZATION_BEAN_NAME)
    private Long parentId;

    @ApiModelProperty("父组织名称")
    @TableField(exist = false)
    private String parentName;

    @ApiModelProperty("排序")
    @TableField("sort")
    private Integer sort;

    @ApiModelProperty("状态 0禁用,1启用")
    @TableField("status")
    private Boolean status;

    @ApiModelProperty("描述")
    @TableField("describe_")
    private String describe;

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

    @ApiModelProperty(value = "customData", name = "扩展数据")
    @TableField(exist = false)
    @EnrichField(bindKey = "id", loader = EnrichConstant.ORGANIZATION_ATTRIBUTE_BEAN_NAME)
    private Map<String, Object> customData;

}
