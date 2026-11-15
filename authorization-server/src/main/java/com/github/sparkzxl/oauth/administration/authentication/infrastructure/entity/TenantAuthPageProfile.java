package com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 租户认证页品牌配置
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-30 17:44:03
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("tenant_auth_page_profile")
@ApiModel(value = "TenantAuthPageProfile对象", description = "租户认证页品牌配置")
public class TenantAuthPageProfile implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("租户ID")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("配置Schema版本")
    @TableField("schema_version")
    private String schemaVersion;

    @ApiModelProperty("草稿配置JSON；仅允许Schema白名单字段")
    @TableField("config_json")
    private String configJson;

    @ApiModelProperty("状态：DRAFT/PUBLISHED/DISABLED")
    @TableField("status")
    private String status;

    @ApiModelProperty("当前发布版本")
    @TableField("published_version")
    private Integer publishedVersion;

    @ApiModelProperty("乐观锁版本")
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
