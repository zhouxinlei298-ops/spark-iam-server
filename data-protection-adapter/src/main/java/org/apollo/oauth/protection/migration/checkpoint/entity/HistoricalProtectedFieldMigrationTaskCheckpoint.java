package org.apollo.oauth.protection.migration.checkpoint.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/** 历史受保护字段迁移任务断点。 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_protected_field_migration_task_checkpoint")
public class HistoricalProtectedFieldMigrationTaskCheckpoint implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("task_id")
    private String taskId;

    @TableField("owner_type")
    private String ownerType;

    @TableField("field_code")
    private String fieldCode;

    @TableField("last_record_id")
    private Long lastRecordId;

    @TableField("last_batch_token")
    private String lastBatchToken;

    @Version
    @TableField("version")
    private Integer version;

    @TableField("completed")
    private Boolean completed;

    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
