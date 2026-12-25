package com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity;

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
 * 客户端密钥提醒任务租约行（复用 sys_iam_event_retention_lease 物理表）
 * </p>
 *
 * <p>该物理表是通用的任务锁表（telemetry 留存任务首建，{@code lock_name} 唯一键作命名空间），
 * 已登记 {@code ignore-table}。oauth 域用本实体 + 专用 Mapper 以 {@code lock_name =
 * client-secret-expiry-reminder} 隔离持锁，不跨域引用 telemetry 类型（跨域持久化债务基线
 * 不增长）。列注释与该表 DDL 列 COMMENT 同源；全部字段显式赋值，不依赖填充器。</p>
 *
 * @author zhouxinlei
 * @since 2026-12-24 20:35:42
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_iam_event_retention_lease")
@ApiModel(value = "ClientSecretJobLeaseRow对象", description = "客户端密钥提醒任务租约行（复用通用任务锁表，lock_name 命名空间隔离）")
public class ClientSecretJobLeaseRow implements Serializable {

    private static final long serialVersionUID = 1L;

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
    @TableField("updated_at")
    private LocalDateTime updatedAt;
}
