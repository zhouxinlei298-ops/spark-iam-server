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
 * 应用接入协议配置
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-16
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_application_protocol_profile")
@ApiModel(value = "ApplicationProtocolProfile对象", description = "应用接入协议配置")
public class ApplicationProtocolProfile implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("所属租户ID")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("应用标识")
    @TableField("app_id")
    private String appId;

    @ApiModelProperty("接入协议：apollo-projected、standard-jwt-oidc、introspection-only")
    @TableField("protocol_profile")
    private String protocolProfile;

    @ApiModelProperty("是否启用；停用时失败关闭")
    @TableField("enabled")
    private Boolean enabled;

    @ApiModelProperty("协议配置版本，管理修改时CAS递增")
    @TableField("profile_version")
    private Long profileVersion;

    @ApiModelProperty("是否为受信内省调用方")
    private Boolean introspectionCallerTrusted;

    @ApiModelProperty("是否允许受信方内省本应用令牌")
    private Boolean introspectionExposable;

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
