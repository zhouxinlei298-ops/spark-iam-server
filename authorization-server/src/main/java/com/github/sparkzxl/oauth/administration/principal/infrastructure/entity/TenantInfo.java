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
 * 租户信息
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-04-25
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("tenant_info")
@ApiModel(value = "TenantInfo对象", description = "租户信息")
public class TenantInfo implements Serializable {

    private static final long serialVersionUID = -867312933071821636L;
    @ApiModelProperty(value = "主键ID", example = "1")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("租户id")
    @TableField(value = "tenant_id")
    private String tenantId;

    @ApiModelProperty("名称")
    @TableField(value = "name", condition = SqlCondition.LIKE)
    private String name;

    @ApiModelProperty(value = "地址")
    @TableField(value = "address")
    private String address;

    @ApiModelProperty(value = "访问地址")
    @TableField(value = "access_url")
    private String accessUrl;

    @ApiModelProperty(value = "联系人")
    @TableField(value = "contact")
    private String contact;

    @ApiModelProperty(value = "邮箱")
    @TableField(value = "email")
    private String email;

    @ApiModelProperty(value = "手机号")
    @TableField(value = "phone_number")
    private String phoneNumber;

    @ApiModelProperty("状态 0禁用,1启用")
    @TableField(value = "status")
    private Boolean status;

    @ApiModelProperty("过期时间")
    @TableField(value = "expiration_date_time")
    private LocalDateTime expirationDateTime;

    @ApiModelProperty("创建时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @ApiModelProperty("更新时间")
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
