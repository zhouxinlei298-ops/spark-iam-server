package com.github.sparkzxl.oauth.protection.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * 受保护字段运行模式治理状态。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_protected_field_mode_state")
public class ProtectionModeState implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("scope_type")
    private String scopeType;

    @TableField("scope_id")
    private String scopeId;

    @TableField("feature_status")
    private String featureStatus;

    @TableField("runtime_mode")
    private String runtimeMode;

    @TableField("data_state")
    private String dataState;

    @TableField("mode_version")
    private Long modeVersion;

    @TableField("previous_mode")
    private String previousMode;

    @TableField("target_mode")
    private String targetMode;

    @TableField("last_operation_type")
    private String lastOperationType;

    @TableField("reason_code")
    private String reasonCode;

    @TableField("operator_id")
    private String operatorId;

    @TableField("approved_by")
    private String approvedBy;

    @TableField("switched_at")
    private LocalDateTime switchedAt;

    @TableField("last_result_code")
    private String lastResultCode;

    @TableField("last_failure_reason_code")
    private String lastFailureReasonCode;

    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
