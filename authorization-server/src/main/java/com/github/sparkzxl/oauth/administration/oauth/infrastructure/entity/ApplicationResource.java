package com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity;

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
 * 应用菜单资源
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-05-14
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_application_resource")
@ApiModel(value = "ApplicationResource对象", description = "应用菜单资源")
public class ApplicationResource implements Serializable {

    private static final long serialVersionUID = 2183554103737984887L;
    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("租户id")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("应用授权ID")
    @TableField("app_id")
    private String appId;

    @ApiModelProperty("资源id(菜单id)")
    @TableField("authority_id")
    private Long authorityId;

    @ApiModelProperty("权限类型MENU:菜单;RESOURCE:资源")
    @TableField("authority_type")
    private String authorityType;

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
