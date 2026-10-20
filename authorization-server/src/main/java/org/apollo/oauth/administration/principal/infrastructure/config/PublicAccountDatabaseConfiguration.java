package org.apollo.oauth.administration.principal.infrastructure.config;

import java.util.Properties;
import org.apache.ibatis.mapping.DatabaseIdProvider;
import org.apache.ibatis.mapping.VendorDatabaseIdProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 通过 JDBC 产品元数据选择仍需隔离的公开账号 SQL 方言。
 * 改密已采用通用语句；操作记录和撤销待办的数据库专用语句仍按产品选择。
 * 不根据请求或调用者输入选择方言，不改变现有无 databaseId 语句的选择。
 *
 * @author zhouxinlei
 * @since 2026-10-19
 */
@Configuration(proxyBeanMethods = false)
public class PublicAccountDatabaseConfiguration {
    /**
     * MyBatis 自动装配消费此唯一元数据提供者，生产和测试复用产品映射。
     *
     * @return 根据 JDBC 产品元数据映射 MySQL/PostgreSQL 方言的提供者
     */
    @Bean
    public DatabaseIdProvider publicAccountDatabaseIdProvider() {
        VendorDatabaseIdProvider provider = new VendorDatabaseIdProvider();
        Properties products = new Properties();
        products.setProperty("MySQL", "mysql");
        products.setProperty("PostgreSQL", "postgresql");
        provider.setProperties(products);
        return provider;
    }
}
