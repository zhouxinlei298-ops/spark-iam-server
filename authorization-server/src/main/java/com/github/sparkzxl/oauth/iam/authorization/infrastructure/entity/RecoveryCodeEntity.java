package com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity;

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
 * 恢复码。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 13:00:00
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_recovery_code")
@ApiModel(value = "RecoveryCodeEntity", description = "恢复码")
public class RecoveryCodeEntity implements Serializable {

    private static final long serialVersionUID = -3468859574164509928L;
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @ApiModelProperty("主键ID")
    private Long id;

    @TableField("tenant_id")
    @ApiModelProperty("租户ID")
    private String tenantId;

    @TableField("user_id")
    @ApiModelProperty("用户ID")
    private Long userId;

    @TableField("code_hash")
    @ApiModelProperty("恢复码摘要")
    private String codeHash;

    @TableField("status")
    @ApiModelProperty("状态：ACTIVE/USED/DISABLED")
    private String status;

    @TableField("used_at")
    @ApiModelProperty("消费时间")
    private LocalDateTime usedAt;

    @TableField(value = "created_at", fill = FieldFill.INSERT)
    @ApiModelProperty("创建时间")
    private LocalDateTime createdAt;
}
