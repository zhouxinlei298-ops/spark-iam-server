package com.github.sparkzxl.oauth.administration.platform.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * 租户交互页前端绑定实体。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-10
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("tenant_interaction_frontend")
@ApiModel(value = "TenantInteractionFrontend对象", description = "租户交互页前端绑定")
public class TenantInteractionFrontend implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("租户ID")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("前端应用ID")
    @TableField("frontend_app_id")
    private String frontendAppId;

    @ApiModelProperty("绑定状态：DRAFT、PUBLISHED、DISABLED")
    @TableField("status")
    private String status;

    @ApiModelProperty("发布版本")
    @TableField("published_version")
    private Integer publishedVersion;

    @ApiModelProperty("乐观锁版本")
    @Version
    @TableField("version")
    private Integer version;

    @ApiModelProperty("创建时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @ApiModelProperty("更新时间")
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @ApiModelProperty("创建人")
    @TableField(value = "created_by", fill = FieldFill.INSERT)
    private Long createdBy;

    @ApiModelProperty("更新人")
    @TableField(value = "updated_by", fill = FieldFill.INSERT_UPDATE)
    private Long updatedBy;
}
