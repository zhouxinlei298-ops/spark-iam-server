package com.github.sparkzxl.oauth.protection.infrastructure.config;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import org.apache.ibatis.session.SqlSessionFactory;
import com.github.sparkzxl.oauth.protection.application.port.ProtectionModeStateStore;
import com.github.sparkzxl.oauth.protection.application.port.UserCenterProtectionOperations;
import com.github.sparkzxl.oauth.protection.application.service.DirectModeOperations;
import com.github.sparkzxl.oauth.protection.application.service.ProtectedModeOperations;
import com.github.sparkzxl.oauth.protection.application.service.ProtectionModeRouter;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectedEntityCatalog;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * 数据保护适配装配测试。
 *
 * <p>锁定 {@link UserCenterProtectionOperations} 的注入目标：三个实现类 Bean 同时存在时，必须仍能按类型解析到
 * {@link ProtectionModeRouter}（唯一 {@code @Primary} 入口），不得再出现“两个候选”导致的启动失败。</p>
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
class DataProtectionAdapterConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(AdapterConfigurationFixture.class);

    @Test
    void resolvesSingleBusinessEntryWhenAllModeImplementationsArePresent() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(ProtectedEntityCatalog.class);
            assertThat(context.getBeansOfType(ProtectedModeOperations.class)).hasSize(1);
            assertThat(context.getBeansOfType(DirectModeOperations.class)).hasSize(1);
            assertThat(context.getBean(UserCenterProtectionOperations.class))
                    .isInstanceOf(ProtectionModeRouter.class);
            assertThat(context.getBeanNamesForType(UserCenterProtectionOperations.class))
                    .contains("userCenterProtectionOperations");
        });
    }

    /**
     * 只装配适配配置和模式状态桩；不引入宿主业务 Bean。
     */
    @Configuration(proxyBeanMethods = false)
    @Import(DataProtectionAdapterConfiguration.class)
    static class AdapterConfigurationFixture {

        /**
         * 模式状态读取桩，避免依赖持久化实现。
         *
         * @return 模式状态桩
         */
        @Bean
        ProtectionModeStateStore protectionModeStateStore() {
            return mock(ProtectionModeStateStore.class);
        }

        /**
         * 内存数据库会话工厂，供 {@code @MapperScan} 注册的 Mapper 依赖，不落库、不建表。
         *
         * @return MyBatis-Plus 会话工厂
         * @throws Exception 会话工厂创建失败时抛出
         */
        @Bean
        SqlSessionFactory sqlSessionFactory() throws Exception {
            MybatisSqlSessionFactoryBean factoryBean = new MybatisSqlSessionFactoryBean();
            factoryBean.setDataSource(new DriverManagerDataSource(
                    "jdbc:h2:mem:adapter-configuration-fixture;MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", ""));
            factoryBean.setConfiguration(new MybatisConfiguration());
            return factoryBean.getObject();
        }
    }
}
