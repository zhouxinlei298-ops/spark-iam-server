package com.github.sparkzxl.oauth.administration.principal.infrastructure.entity;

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
 * 社交供应商
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-18 17:23:16
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_social_provider")
@ApiModel(value = "SocialProvider对象", description = "社交供应商")
public class SocialProvider implements Serializable {

    private static final long serialVersionUID = 163521081171769473L;
    @ApiModelProperty("主键 ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("供应商目录编码")
    @TableField("provider_code")
    private String providerCode;

    @ApiModelProperty("默认展示名称")
    @TableField("display_name")
    private String displayName;

    @ApiModelProperty("默认图标")
    @TableField("icon")
    private String icon;

    @ApiModelProperty("适配器类型，例如 JUSTAUTH")
    @TableField("adapter_type")
    private String adapterType;

    @ApiModelProperty("适配器内供应商 source")
    @TableField("adapter_source")
    private String adapterSource;

    @ApiModelProperty("状态：0-禁用，1-启用")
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
