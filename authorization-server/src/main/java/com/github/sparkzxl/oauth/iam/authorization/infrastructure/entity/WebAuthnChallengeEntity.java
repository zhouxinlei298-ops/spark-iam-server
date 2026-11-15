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
 * WebAuthn挑战记录。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 11:10:00
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_webauthn_challenge")
@ApiModel(value = "WebAuthnChallengeEntity", description = "WebAuthn挑战记录")
public class WebAuthnChallengeEntity implements Serializable {

    private static final long serialVersionUID = 1991586686764873398L;
    @ApiModelProperty("Challenge ID")
    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    @ApiModelProperty("租户ID")
    @TableField("tenant_id")
    private String tenantId;

    @ApiModelProperty("用户ID")
    @TableField("user_id")
    private Long userId;

    @ApiModelProperty("交互ID")
    @TableField("interaction_id")
    private String interactionId;

    @ApiModelProperty("服务端发起请求快照")
    @TableField("request_json")
    private String requestJson;

    @ApiModelProperty("服务端有效策略快照")
    @TableField("policy_json")
    private String policyJson;

    @ApiModelProperty("客户端ID")
    @TableField("client_id")
    private String clientId;

    @ApiModelProperty("Challenge摘要")
    @TableField("challenge_hash")
    private String challengeHash;

    @ApiModelProperty("RP ID")
    @TableField("rp_id")
    private String rpId;

    @ApiModelProperty("允许Origin")
    @TableField("allowed_origins_snapshot")
    private String allowedOriginsSnapshot;

    @ApiModelProperty("用途：REGISTRATION/AUTHENTICATION")
    @TableField("purpose")
    private String purpose;

    @ApiModelProperty("状态：PENDING/VERIFYING/CONSUMED/EXPIRED/FAILED")
    @TableField("status")
    private String status;

    @ApiModelProperty("验证次数")
    @TableField("attempt_count")
    private Integer attemptCount;

    @ApiModelProperty("过期时间")
    @TableField("expires_at")
    private LocalDateTime expiresAt;

    @ApiModelProperty("认领时间")
    @TableField("claimed_at")
    private LocalDateTime claimedAt;

    @ApiModelProperty("消费时间")
    @TableField("consumed_at")
    private LocalDateTime consumedAt;

    @ApiModelProperty("失败时间")
    @TableField("failed_at")
    private LocalDateTime failedAt;

    @ApiModelProperty("失败分类")
    @TableField("failure_code")
    private String failureCode;

    @ApiModelProperty("创建时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
