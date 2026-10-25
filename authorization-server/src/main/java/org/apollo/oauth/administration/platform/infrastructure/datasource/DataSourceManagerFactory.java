package org.apollo.oauth.administration.platform.infrastructure.datasource;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.PreDestroy;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apollo.oauth.administration.platform.domain.model.DatabaseType;
import org.apollo.oauth.administration.platform.infrastructure.entity.DatasourceConfig;
import org.apollo.oauth.administration.shared.application.port.CurrentTenantProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 动态数据源管理工厂，缓存 HikariDataSource 及其关联的事务管理器和 JdbcTemplate。
 * 以“租户 + 数据源编码”为缓存 key，避免每次工单执行时重复创建连接池。
 * 数据源配置变更时通过 {@link #evict} 或 {@link #rebuild} 刷新缓存。
 *
 * @author zhouxinlei
 * @since 2025-04-10
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataSourceManagerFactory {

    private final ConcurrentHashMap<String, DataSourceBundle> cache = new ConcurrentHashMap<>();

    private final CurrentTenantProvider currentTenantProvider;

    /**
     * 获取或创建数据源，若缓存中已存在则直接返回
     *
     * @param config 数据源配置
     * @return DataSourceBundle
     */
    public DataSourceBundle getOrCreate(DatasourceConfig config) {
        String cacheKey = cacheKey(config);
        synchronized (cache) {
            DataSourceBundle existing = cache.get(cacheKey);
            if (existing != null) {
                return existing;
            }
            DataSourceBundle created = createBundle(config);
            cache.put(cacheKey, created);
            return created;
        }
    }

    /**
     * 清除指定数据源缓存并关闭连接池
     *
     * @param code   数据源编码
     * @param config 配置参数
     */
    public void evict(DatasourceConfig config) {
        String cacheKey = cacheKey(config);
        synchronized (cache) {
            DataSourceBundle removed = cache.remove(cacheKey);
            if (removed != null) {
                removed.close();
                log.info("数据源缓存已清除: {}", cacheKey);
            }
        }
    }

    /**
     * 重建指定数据源，先清除旧缓存再创建新连接池
     *
     * @param config 数据源配置
     */
    public void rebuild(DatasourceConfig config) {
        String cacheKey = cacheKey(config);
        DataSourceBundle replacement = createBundle(config);
        synchronized (cache) {
            DataSourceBundle removed = cache.put(cacheKey, replacement);
            if (removed != null) {
                removed.close();
            }
        }
        log.info("数据源缓存已重建: {}", cacheKey);
    }

    /**
     * 应用关闭时清理所有缓存的数据源连接池
     */
    @PreDestroy
    public void destroy() {
        synchronized (cache) {
            cache.forEach((key, bundle) -> bundle.close());
            cache.clear();
        }
        log.info("所有数据源缓存已清理");
    }

    private String cacheKey(DatasourceConfig config) {
        String tenantId = config.getTenantId();
        if (tenantId == null || tenantId.isEmpty()) {
            tenantId = currentTenantProvider.currentTenantId();
        }
        return tenantId + ":" + config.getCode();
    }

    private DataSourceBundle createBundle(DatasourceConfig config) {
        HikariDataSource dataSource = createDataSource(config);
        return new DataSourceBundle(dataSource);
    }

    /**
     * 根据配置创建 HikariDataSource 连接池
     *
     * @param config 数据源配置
     * @return HikariDataSource
     */
    private HikariDataSource createDataSource(DatasourceConfig config) {
        DatabaseType dbType = DatabaseType.fromName(config.getDbType());
        HikariConfig hikariConfig = new HikariConfig();
        hikariConfig.setJdbcUrl(dbType.buildUrl(config.getHost(), config.getPort(), config.getDatabaseName()));
        hikariConfig.setUsername(config.getUsername());
        hikariConfig.setPassword(config.getPassword());
        hikariConfig.setDriverClassName(dbType.driverClassName());
        hikariConfig.setMaximumPoolSize(10);
        hikariConfig.setConnectionTimeout(30000);
        hikariConfig.setIdleTimeout(600000);
        return new HikariDataSource(hikariConfig);
    }

    /**
     * 数据源捆绑包，封装 HikariDataSource 及其关联的 Spring 事务管理组件
     *
     * @author zhouxinlei
     * @since 2026-07-20
     */
    @Getter
    public static class DataSourceBundle {

        private final HikariDataSource dataSource;
        private final DataSourceTransactionManager transactionManager;
        private final TransactionTemplate transactionTemplate;
        private final JdbcTemplate jdbcTemplate;

        /**
         * DataSourceBundle构造器。
         *
         * @param dataSource 数据来源参数
         */
        public DataSourceBundle(HikariDataSource dataSource) {
            this.dataSource = dataSource;
            this.transactionManager = new DataSourceTransactionManager(dataSource);
            this.transactionTemplate = new TransactionTemplate(transactionManager);
            this.jdbcTemplate = new JdbcTemplate(dataSource);
        }

        /**
         * 关闭连接池并释放资源
         */
        public void close() {
            if (dataSource != null && !dataSource.isClosed()) {
                dataSource.close();
            }
        }
    }
}
