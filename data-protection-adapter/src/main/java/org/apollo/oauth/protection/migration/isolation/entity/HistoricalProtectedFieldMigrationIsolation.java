package org.apollo.oauth.protection.migration.isolation.entity;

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
 * 历史保护字段迁移Isolation。
 *
 * @author zhouxinlei
 * @since 2026-08-14
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_protected_field_migration_isolation")
public class HistoricalProtectedFieldMigrationIsolation implements Serializable {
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

    @TableField("source")
    private String source;

    @TableField("result_code")
    private String resultCode;

    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
