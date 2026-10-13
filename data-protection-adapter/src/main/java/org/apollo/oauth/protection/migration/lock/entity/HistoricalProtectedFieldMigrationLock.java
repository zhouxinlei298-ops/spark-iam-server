package org.apollo.oauth.protection.migration.lock.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/** 历史受保护字段迁移数据库租约锁。 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_protected_field_migration_lock")
public class HistoricalProtectedFieldMigrationLock implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "lock_name", type = IdType.INPUT)
    private String lockName;

    @TableField("lock_owner")
    private String lockOwner;

    @TableField("locked_until")
    private LocalDateTime lockedUntil;
}
