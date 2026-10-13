package org.apollo.oauth.protection.infrastructure.config;

import org.apollo.oauth.protection.mode.application.service.ProtectionModeStateStore;
import org.apollo.oauth.protection.catalog.ClassPathProtectionCatalogLoader;
import org.apollo.oauth.protection.catalog.ProtectedEntityCatalog;
import org.apollo.oauth.protection.operation.DirectModeOperations;
import org.apollo.oauth.protection.operation.ProtectedModeOperations;
import org.apollo.oauth.protection.operation.ProtectionModeRouter;
import org.apollo.oauth.protection.operation.UserCenterProtectionOperations;
import org.apollo.protection.sdk.mapping.ProtectedEntityScanner;
import org.apollo.protection.sdk.write.ProtectionTransactionOperations;
import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 数据保护适配模块装配入口。
 *
 * <p>主应用扫描 {@code org.apollo.oauth}，本配置使用同根 protection 包被发现；Mapper 与
 * XML 仍显式声明，避免依赖宿主业务包扫描顺序。</p>
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
@Configuration
@EnableConfigurationProperties(DataProtectionAdapterProperties.class)
@MapperScan(basePackages = "org.apollo.oauth.protection.**.infrastructure.mapper", annotationClass = Mapper.class)
public class DataProtectionAdapterConfiguration {

    /**
     * JSON 保护目录加载器。
     *
     * @param properties 适配配置
     * @return 目录加载器
     */
    @Bean
    @ConditionalOnMissingBean(ClassPathProtectionCatalogLoader.class)
    public ClassPathProtectionCatalogLoader protectionCatalogLoader(
            DataProtectionAdapterProperties properties) {
        return new ClassPathProtectionCatalogLoader(properties);
    }

    /**
     * 启动期保护实体目录。
     *
     * @param loader 目录加载器
     * @return 已校验目录
     */
    @Bean
    @ConditionalOnMissingBean(ProtectedEntityCatalog.class)
    public ProtectedEntityCatalog protectedEntityCatalog(ClassPathProtectionCatalogLoader loader) {
        return loader.load();
    }

    /**
     * PROTECTED 模式实现。
     *
     * @param operations SDK 保护事务操作器，延迟解析
     * @return PROTECTED 模式实现
     */
    @Bean
    @ConditionalOnMissingBean(ProtectedModeOperations.class)
    public ProtectedModeOperations protectedModeOperations(
            ObjectProvider<ProtectionTransactionOperations> operations) {
        return new ProtectedModeOperations(operations);
    }

    /**
     * DIRECT 模式实现，不依赖 Embedded Client。
     *
     * @param scanner 本地保护实体扫描器
     * @return DIRECT 模式实现
     */
    @Bean
    @ConditionalOnMissingBean(DirectModeOperations.class)
    public DirectModeOperations directModeOperations(ObjectProvider<ProtectedEntityScanner> scanner) {
        return new DirectModeOperations(scanner);
    }

    /**
     * 业务侧唯一保护事务入口。
     *
     * @param stateStore         模式状态
     * @param protectedOperations PROTECTED 实现
     * @param directOperations    DIRECT 实现
     * @return 模式路由入口
     */
    @Bean
    @ConditionalOnMissingBean(UserCenterProtectionOperations.class)
    public UserCenterProtectionOperations userCenterProtectionOperations(
            ProtectionModeStateStore stateStore,
            ObjectProvider<ProtectedModeOperations> protectedOperations,
            ObjectProvider<DirectModeOperations> directOperations) {
        return new ProtectionModeRouter(stateStore, protectedOperations, directOperations);
    }
}
