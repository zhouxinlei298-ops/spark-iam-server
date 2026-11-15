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
 * Scope扩展声明映射器
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:01:24
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_scope_claim_mapper")
@ApiModel(value = "ScopeClaimMapper对象", description = "Scope扩展声明映射器")
public class ScopeClaimMapper implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("scope编码，引用 sys_oauth_scope.scope_code")
    @TableField("scope_code")
    private String scopeCode;

    @ApiModelProperty("声明名称，如 mfa_enabled / userType")
    @TableField("claim_name")
    private String claimName;

    @ApiModelProperty("来源类型 USER_ATTRIBUTE/USER_PROPERTY/STATIC")
    @TableField("source_type")
    private String sourceType;

    @ApiModelProperty("来源表达式：属性键/属性名/静态字面值")
    @TableField("source_expr")
    private String sourceExpr;

    @ApiModelProperty("目标令牌位置，逗号分隔")
    @TableField("token_targets")
    private String tokenTargets;

    @ApiModelProperty("是否需要确认授权")
    @TableField("consent_required")
    private Boolean consentRequired;

    @ApiModelProperty("是否系统锁定（平台内置不可改）")
    @TableField("is_system_locked")
    private Boolean isSystemLocked;

    @ApiModelProperty("排序号（声明输出顺序）")
    @TableField("sort_order")
    private Integer sortOrder;

    @ApiModelProperty("是否启用 0禁用/1启用")
    @TableField("enabled")
    private Boolean enabled;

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
