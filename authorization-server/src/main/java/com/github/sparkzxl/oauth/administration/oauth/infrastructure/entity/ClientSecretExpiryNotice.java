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
 * 客户端密钥到期提醒台账：同一密钥同一阈值同一到期快照只提醒一次
 * </p>
 *
 * <p>0014 到期治理（DDL：scripts/sql/v2/{mysql,postgresql}/0016-client-secret-expiry-notice.sql）。
 * 唯一键 (secret_id, threshold_days, expiry_snapshot) 含有效到期快照，人工回填
 * {@code expires_at} 使到期日变化后可重新提醒。本表是平台级全局表（提醒任务在无请求
 * 上下文的调度线程跨租户读写），租户豁免登记在 {@code config/bootstrap-mybatis.yaml}
 * 的 {@code ignore-table}；{@code tenantId} 仅作审计记录，不参与租户过滤。
 * 第一期无 HTTP 管理入口。字段注释与 DDL 列 COMMENT 同源。
 * 发送尝试与状态由 {@code ClientSecretExpiryReminderJob} 维护，全部字段显式赋值，
 * 不依赖填充器（调度线程无请求上下文，避免填充器行为不确定）。</p>
 *
 * @author zhouxinlei
 * @since 2026-12-24 20:35:42
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_client_secret_expiry_notice")
@ApiModel(value = "ClientSecretExpiryNotice对象", description = "客户端密钥到期提醒台账：同一密钥同一阈值同一到期快照只提醒一次")
public class ClientSecretExpiryNotice implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 提醒状态：已占位待发送。 */
    public static final String STATUS_PENDING = "PENDING";
    /** 提醒状态：已发送。 */
    public static final String STATUS_SENT = "SENT";
    /** 提醒状态：发送失败待重试。 */
    public static final String STATUS_FAILED = "FAILED";
    /** 提醒渠道：AlarmClient 运维群。 */
    public static final String CHANNEL_ALARM = "alarm";

    @ApiModelProperty("主键ID（雪花）")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("客户端密钥行ID（sys_application_client_secret.id）")
    @TableField("secret_id")
    private Long secretId;

    @ApiModelProperty("应用ID")
    @TableField("app_id")
    private String appId;

    @ApiModelProperty("密钥归属租户ID（审计记录；本表为平台级全局表，不参与租户拦截）")
    @TableField("tenant_id")
    private String tenantId;

    @ApiModelProperty("提前提醒天数阈值：30/7/1")
    @TableField("threshold_days")
    private Integer thresholdDays;

    @ApiModelProperty("提醒时的有效到期快照 min(expires_at, issued_at+maxLifetime)；到期日变化后可重新提醒")
    @TableField("expiry_snapshot")
    private LocalDateTime expirySnapshot;

    @ApiModelProperty("提醒渠道：alarm=AlarmClient 运维群")
    @TableField("channel")
    private String channel;

    @ApiModelProperty("提醒状态：PENDING=已占位待发送 SENT=已发送 FAILED=发送失败待重试")
    @TableField("status")
    private String status;

    @ApiModelProperty("已尝试发送次数（含失败），达到上限后不再自动重试")
    @TableField("attempt_count")
    private Integer attemptCount;

    @ApiModelProperty("发送成功时间；status=SENT 时必填")
    @TableField("notified_at")
    private LocalDateTime notifiedAt;

    @ApiModelProperty("创建时间（占位时间）")
    @TableField("created_at")
    private LocalDateTime createdAt;

    @ApiModelProperty("更新时间")
    @TableField("updated_at")
    private LocalDateTime updatedAt;
}
