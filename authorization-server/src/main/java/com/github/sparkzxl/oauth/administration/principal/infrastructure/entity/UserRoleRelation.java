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
 * 用户角色关联表
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-01-06 16:38:04
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_user_role_relation")
@ApiModel(value = "UserRoleRelation对象", description = "用户角色关联表")
public class UserRoleRelation implements Serializable {

    private static final long serialVersionUID = 6859921366532833193L;
    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("用户ID")
    @TableField("user_id")
    private Long userId;

    @ApiModelProperty("组织ID（0-全局，>0-具体组织）")
    @TableField("organization_id")
    private Long organizationId;

    @ApiModelProperty("关联类型: role, station, enterprise")
    @TableField("relation_type")
    private String relationType;

    @ApiModelProperty("关联ID")
    @TableField("relation_id")
    private String relationId;

    @ApiModelProperty("租户id")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("创建时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @ApiModelProperty("更新时间")
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
