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
 * 受保护字段明文揭示审计。
 *
 * <p>仅保存审计元数据，严禁记录明文、密文、字段值、主体标识或原始揭示原因。</p>
 *
 * @author zhouxinlei
 * @since 2026-08-20
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_protected_field_reveal_audit")
public class ProtectedFieldRevealAudit implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("tenant_id")
    private String tenantId;

    @TableField("gateway_caller")
    private String gatewayCaller;

    @TableField("requester_caller")
    private String requesterCaller;

    @TableField("owner_type")
    private String ownerType;

    @TableField("owner_count")
    private Integer ownerCount;

    @TableField("field_codes")
    private String fieldCodes;

    @TableField("purpose")
    private String purpose;

    @TableField("reason_hash")
    private String reasonHash;

    @TableField("correlation_id")
    private String correlationId;

    @TableField("result_code")
    private String resultCode;

    @TableField("stage")
    private String stage;

    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
