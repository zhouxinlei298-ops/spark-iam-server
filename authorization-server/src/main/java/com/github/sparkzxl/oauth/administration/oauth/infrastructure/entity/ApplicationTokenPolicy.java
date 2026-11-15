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
 * 应用令牌TTL覆盖策略
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_application_token_policy")
@ApiModel(value = "ApplicationTokenPolicy对象", description = "应用令牌TTL覆盖策略")
public class ApplicationTokenPolicy implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("租户ID")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("应用ID")
    @TableField("app_id")
    private String appId;

    @ApiModelProperty("access token TTL覆盖")
    @TableField("access_token_ttl_override")
    private Integer accessTokenTtlOverride;

    @ApiModelProperty("refresh token TTL覆盖")
    @TableField("refresh_token_ttl_override")
    private Integer refreshTokenTtlOverride;

    @ApiModelProperty("authorization code TTL覆盖")
    @TableField("authorization_code_ttl_override")
    private Integer authorizationCodeTtlOverride;

    @ApiModelProperty("ID token TTL覆盖")
    @TableField("id_token_ttl_override")
    private Integer idTokenTtlOverride;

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
