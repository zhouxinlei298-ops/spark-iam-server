package org.apollo.oauth.protection.migration.failure.entity;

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
 * 历史受保护字段迁移的字段级失败清单。
 *
 * <p>字段级失败无法安全定位到单条业务记录，只保存保护字段、处理状态和时间，不保存异常详情或敏感值。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-08
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_protected_field_migration_failure")
public class HistoricalProtectedFieldMigrationFailure implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("owner_type")
    private String ownerType;

    @TableField("field_code")
    private String fieldCode;

    @TableField("reason_code")
    private String reasonCode;

    @TableField("status")
    private String status;

    @TableField("last_failed_at")
    private LocalDateTime lastFailedAt;

    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
