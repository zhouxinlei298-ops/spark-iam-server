package org.apollo.oauth.protection.migration.lock.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apollo.oauth.protection.migration.lock.entity.HistoricalProtectedFieldMigrationLock;

/** 历史受保护字段迁移数据库租约锁 Mapper。 */
@Mapper
@InterceptorIgnore(tenantLine = "true")
public interface HistoricalProtectedFieldMigrationLockMapper
        extends BaseMapper<HistoricalProtectedFieldMigrationLock> {
}
