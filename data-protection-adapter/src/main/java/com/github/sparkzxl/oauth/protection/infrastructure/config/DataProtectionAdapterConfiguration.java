package com.github.sparkzxl.oauth.protection.infrastructure.config;

import org.apache.ibatis.annotations.Mapper;
import com.github.sparkzxl.oauth.protection.application.port.ProtectionModeStateStore;
import com.github.sparkzxl.oauth.protection.application.port.UserCenterProtectionOperations;
import com.github.sparkzxl.oauth.protection.application.service.DirectModeOperations;
import com.github.sparkzxl.oauth.protection.application.service.ProtectedModeOperations;
import com.github.sparkzxl.oauth.protection.application.service.ProtectionModeRouter;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectedEntityCatalog;
import com.github.sparkzxl.oauth.protection.infrastructure.adapter.ClassPathProtectionCatalogLoader;
import com.github.sparkzxl.protection.sdk.mapping.ProtectedEntityScanner;
import com.github.sparkzxl.protection.sdk.write.ProtectionTransactionOperations;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/**
 * 数据保护适配模块装配入口。
 *
 * <p>主应用扫描 {@code com.github.sparkzxl.oauth}，本配置使用同根 protection 包被发现；Mapper 与
 * XML 仍显式声明，避免依赖宿主业务包扫描顺序。</p>
 *
 * <p>本类是宿主普通 {@code @Configuration}，不是自动配置：不得再用 {@code @ConditionalOnMissingBean}
 * 判断“是否已有同类型 Bean”。{@code ProtectedModeOperations}、{@code DirectModeOperations} 与
 * {@code ProtectionModeRouter} 都实现 {@link UserCenterProtectionOperations}，一旦在路由 Bean 上按该类型判断
 * 存在性，先注册的两个模式实现会让路由 Bean 被整体跳过，业务侧注入退化为两个候选并启动失败。
 * 因此这里固定注册全部三个 Bean，并用 {@link Primary} 声明唯一对外入口。</p>
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
@Configuration
@EnableConfigurationProperties(DataProtectionAdapterProperties.class)
@MapperScan(basePackages = "com.github.sparkzxl.oauth.protection.infrastructure.mapper", annotationClass = Mapper.class)
public class DataProtectionAdapterConfiguration {

    /**
     * JSON 保护目录加载器。
     *
     * @param properties 适配配置
     * @return 目录加载器
     */
    @Bean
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
    public DirectModeOperations directModeOperations(ObjectProvider<ProtectedEntityScanner> scanner) {
        return new DirectModeOperations(scanner);
    }

    /**
     * 业务侧唯一保护事务入口。
     *
     * <p>返回模式路由，并以 {@link Primary} 声明它是 {@link UserCenterProtectionOperations} 的默认注入目标；
     * {@code ProtectedModeOperations} 与 {@code DirectModeOperations} 只作为路由内部实现，不供业务直接注入。</p>
     *
     * @param stateStore         模式状态
     * @param protectedOperations PROTECTED 实现
     * @param directOperations    DIRECT 实现
     * @return 模式路由入口
     */
    @Bean
    @Primary
    public UserCenterProtectionOperations userCenterProtectionOperations(
            ProtectionModeStateStore stateStore,
            ObjectProvider<ProtectedModeOperations> protectedOperations,
            ObjectProvider<DirectModeOperations> directOperations) {
        return new ProtectionModeRouter(stateStore, protectedOperations, directOperations);
    }
}
