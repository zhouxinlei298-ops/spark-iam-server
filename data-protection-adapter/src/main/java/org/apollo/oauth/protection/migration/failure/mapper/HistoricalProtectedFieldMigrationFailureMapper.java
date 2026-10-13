package org.apollo.oauth.protection.migration.failure.mapper;

import com.github.sparkzxl.mybatis.base.mapper.SuperMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apollo.oauth.protection.migration.failure.entity.HistoricalProtectedFieldMigrationFailure;

/**
 * 字段级迁移失败清单 Mapper。
 *
 * @author zhouxinlei
 * @since 2026-09-08
 */
@Mapper
public interface HistoricalProtectedFieldMigrationFailureMapper extends SuperMapper<HistoricalProtectedFieldMigrationFailure> {
}
