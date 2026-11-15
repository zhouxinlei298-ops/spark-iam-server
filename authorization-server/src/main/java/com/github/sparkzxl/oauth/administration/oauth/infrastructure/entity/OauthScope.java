package com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity;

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
 * 全局Scope目录
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 09:58:26
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_oauth_scope")
@ApiModel(value = "OauthScope对象", description = "全局Scope目录")
public class OauthScope implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("scope编码")
    @TableField("scope_code")
    private String scopeCode;

    @ApiModelProperty("scope名称")
    @TableField("scope_name")
    private String scopeName;

    @ApiModelProperty("类型 STANDARD/CUSTOM")
    @TableField("scope_type")
    private String scopeType;

    @ApiModelProperty("描述")
    @TableField("description")
    private String description;

    @ApiModelProperty("是否系统锁定")
    @TableField("is_system_locked")
    private Boolean isSystemLocked;

    @ApiModelProperty("是否需要确认授权")
    @TableField("consent_required")
    private Boolean consentRequired;

    @ApiModelProperty("是否在同意页显示")
    @TableField("display_on_consent")
    private Boolean displayOnConsent;

    @ApiModelProperty("是否发布到 OIDC Discovery")
    @TableField("discovery_enabled")
    private Boolean discoveryEnabled;

    @ApiModelProperty("状态")
    @TableField("status")
    private Boolean status;

    @ApiModelProperty("创建时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @ApiModelProperty("创建人")
    @TableField(value = "created_by", fill = FieldFill.INSERT)
    private Long createdBy;

    @ApiModelProperty("更新时间")
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @ApiModelProperty("更新人")
    @TableField(value = "updated_by", fill = FieldFill.INSERT_UPDATE)
    private Long updatedBy;
}
