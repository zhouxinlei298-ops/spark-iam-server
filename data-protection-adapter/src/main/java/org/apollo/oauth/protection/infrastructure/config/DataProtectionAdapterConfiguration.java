package org.apollo.oauth.protection.infrastructure.config;

import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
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
@MapperScan(basePackages = "org.apollo.oauth.protection.**.mapper", annotationClass = Mapper.class)
public class DataProtectionAdapterConfiguration {
}
