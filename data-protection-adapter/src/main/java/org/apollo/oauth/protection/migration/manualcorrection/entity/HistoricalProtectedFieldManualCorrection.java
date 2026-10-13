package org.apollo.oauth.protection.migration.manualcorrection.entity;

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
 * 历史受保护字段迁移人工修正清单。
 *
 * <p>只保存定位和处理状态，不保存原始值、密文、掩码或检索索引。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-17 16:20:00
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_protected_field_manual_correction")
public class HistoricalProtectedFieldManualCorrection implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("tenant_id")
    private String tenantId;

    @TableField("owner_type")
    private String ownerType;

    @TableField("field_code")
    private String fieldCode;

    @TableField("record_id")
    private Long recordId;

    @TableField("owner_id")
    private Long ownerId;

    @TableField(value = "owner_name", exist = false)
    private String ownerName;

    @TableField("reason_code")
    private String reasonCode;

    @TableField("status")
    private String status;

    @TableField("cleared_at")
    private LocalDateTime clearedAt;

    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
