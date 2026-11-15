package com.github.sparkzxl.oauth.iam.telemetry.infrastructure.entity;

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
 * IAM可观测性保留任务租约
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-03 16:19:02
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_iam_event_retention_lease")
@ApiModel(value = "IamObservabilityRetentionLease对象", description = "IAM可观测性保留任务租约")
public class IamObservabilityRetentionLease implements Serializable {

    private static final long serialVersionUID = 2323961254717042892L;
    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("租约名称")
    @TableField("lock_name")
    private String lockName;

    @ApiModelProperty("持锁实例标识")
    @TableField("locked_by")
    private String lockedBy;

    @ApiModelProperty("租约到期时间")
    @TableField("locked_until")
    private LocalDateTime lockedUntil;

    @ApiModelProperty("最后更新时间")
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
