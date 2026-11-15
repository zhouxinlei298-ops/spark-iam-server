package com.github.sparkzxl.oauth.administration.platform.infrastructure.datasource;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.PreDestroy;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.application.port.DatasourceTargetPolicy;
import com.github.sparkzxl.oauth.administration.platform.domain.model.DatabaseType;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.DatasourceConfig;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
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
    private final DatasourceTargetPolicy datasourceTargetPolicy;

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
            // A-04（2026-11-05）：建池前对目标地址二次解析校验（保存时已校验过一次），
            // 保证实际连接的 IP 与保存时判定一致，防 DNS rebinding。
            datasourceTargetPolicy.assertConnectable(config.getHost());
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
        // A-04：连接超时设上限，防保存/执行路径长时间挂起
        hikariConfig.setConnectionTimeout(10_000);
        hikariConfig.setIdleTimeout(600000);
        // A-04：显式关闭 MySQL 驱动的高危连接参数（防御纵深；未知属性被其他驱动忽略），
        // 防 LOCAL INFILE 读取服务端文件、反序列化 gadget 与多语句注入面
        hikariConfig.addDataSourceProperty("allowLoadLocalInfile", "false");
        hikariConfig.addDataSourceProperty("allowUrlInLocalInfile", "false");
        hikariConfig.addDataSourceProperty("autoDeserialize", "false");
        hikariConfig.addDataSourceProperty("allowMultiQueries", "false");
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
