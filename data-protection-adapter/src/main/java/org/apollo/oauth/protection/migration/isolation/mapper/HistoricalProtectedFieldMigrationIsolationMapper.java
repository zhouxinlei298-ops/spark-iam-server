package org.apollo.oauth.protection.migration.isolation.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.github.sparkzxl.mybatis.base.mapper.SuperMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apollo.oauth.protection.migration.isolation.entity.HistoricalProtectedFieldMigrationIsolation;

/**
 * 历史受保护字段迁移隔离 Mapper。
 *
 * @author zhouxinlei
 * @since 2026-08-14
 */
@Mapper
@InterceptorIgnore(tenantLine = "true")
public interface HistoricalProtectedFieldMigrationIsolationMapper extends SuperMapper<HistoricalProtectedFieldMigrationIsolation> {
}
