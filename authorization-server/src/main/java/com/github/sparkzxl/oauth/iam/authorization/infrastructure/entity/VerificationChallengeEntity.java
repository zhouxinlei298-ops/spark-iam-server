package com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity;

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
 * 附加验证 Challenge。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_verification_challenge")
@ApiModel(value = "VerificationChallengeEntity", description = "附加验证 Challenge")
public class VerificationChallengeEntity implements Serializable {

    private static final long serialVersionUID = 2026091200000000001L;

    @ApiModelProperty("Challenge ID")
    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    @ApiModelProperty("租户ID")
    @TableField("tenant_id")
    private String tenantId;

    @ApiModelProperty("用户ID")
    @TableField("user_id")
    private Long userId;

    @ApiModelProperty("客户端ID")
    @TableField("client_id")
    private String clientId;

    @ApiModelProperty("交互ID")
    @TableField("interaction_id")
    private String interactionId;

    @ApiModelProperty("Flow会话引用")
    @TableField("flow_session_reference")
    private String flowSessionReference;

    @ApiModelProperty("附加验证方法：TOTP/SMS_OTP/RECOVERY_CODE")
    @TableField("verification_method")
    private String verificationMethod;

    @ApiModelProperty("Proof类型")
    @TableField("proof_kind")
    private String proofKind;

    @ApiModelProperty("验证码摘要")
    @TableField("expected_proof_hash")
    private String expectedProofHash;

    @ApiModelProperty("投递目标摘要")
    @TableField("delivery_target_hash")
    private String deliveryTargetHash;

    @ApiModelProperty("状态：PENDING/VERIFYING/CONSUMED/EXPIRED/FAILED/LOCKED")
    @TableField("status")
    private String status;

    @ApiModelProperty("验证次数")
    @TableField("attempts")
    private Integer attempts;

    @ApiModelProperty("重发次数")
    @TableField("resend_count")
    private Integer resendCount;

    @ApiModelProperty("最近发送时间")
    @TableField("last_sent_at")
    private LocalDateTime lastSentAt;

    @ApiModelProperty("过期时间")
    @TableField("expires_at")
    private LocalDateTime expiresAt;

    @ApiModelProperty("消费时间")
    @TableField("consumed_at")
    private LocalDateTime consumedAt;

    @ApiModelProperty("创建时间")
    @TableField("created_at")
    private LocalDateTime createdAt;
}
