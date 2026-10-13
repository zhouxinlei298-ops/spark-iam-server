package org.apollo.oauth.protection.migration.checkpoint.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.github.sparkzxl.mybatis.base.mapper.SuperMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apollo.oauth.protection.migration.checkpoint.entity.HistoricalProtectedFieldMigrationTaskCheckpoint;

/** 历史受保护字段迁移任务断点 Mapper。 */
@Mapper
@InterceptorIgnore(tenantLine = "true")
public interface HistoricalProtectedFieldMigrationTaskCheckpointMapper
        extends SuperMapper<HistoricalProtectedFieldMigrationTaskCheckpoint> {
}
