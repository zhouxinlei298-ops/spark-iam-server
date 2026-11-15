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
 * 认证尝试记录
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_client_auth_attempt")
@ApiModel(value = "ClientAuthAttempt对象", description = "认证尝试记录")
public class ClientAuthAttempt implements Serializable {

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

    @ApiModelProperty("标识值")
    @TableField("identifier")
    private String identifier;

    @ApiModelProperty("标识类型编码 CLIENT_ID/USERNAME_HASH/IP")
    @TableField("identifier_type")
    private String identifierType;

    @ApiModelProperty("尝试类型编码 CLIENT_AUTH/RESOURCE_OWNER_CREDENTIAL")
    @TableField("attempt_type")
    private String attemptType;

    @ApiModelProperty("是否成功")
    @TableField("success")
    private Boolean success;

    @ApiModelProperty("发生时间")
    @TableField("occurred_at")
    private LocalDateTime occurredAt;
}
