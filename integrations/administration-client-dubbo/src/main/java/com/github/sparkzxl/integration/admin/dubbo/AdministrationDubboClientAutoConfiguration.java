package com.github.sparkzxl.integration.admin.dubbo;

import org.apache.dubbo.config.annotation.DubboReference;
import com.github.sparkzxl.integration.admin.api.principal.access.MenuAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.access.RoleAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.access.RoleAuthorityAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.user.UserAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.organization.OrganizationAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.organization.OrganizationGroupAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.organization.StationAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.platform.area.AreaAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.platform.dictionary.DictionaryAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.platform.protection.ProtectedFieldRevealAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.platform.protection.ProtectedFieldRevealAuditAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.platform.protection.UserPlaintextDataAdministrationOperations;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/**
 * Dubbo 传输的 Administration 适配器装配。
 *
 * <p>适配器注册属于 {@code administration-client-dubbo}：只要宿主持有 Dubbo 运行时且
 * {@code spark.iam-server.administration.transport=dubbo}，本配置就注册全部契约 Bean，宿主不必再自写
 * {@code DubboAdministrationConfiguration}。所有 Bean 都带 {@link ConditionalOnMissingBean}，
 * 宿主自定义实现或既有的组件扫描优先。</p>
 *
 * <p>每个适配器 Bean 都标 {@link Primary}：适配器内部持有一个同接口的 {@code @DubboReference}
 * 代理，若两者都按类型可见，宿主注入会出现同类型歧义；标记适配器为 primary 后，业务代码注入契约接口
 * 一律命中带上下文绑定与失败翻译的适配器。宿主因此不必再自写 {@code DubboAdministrationConfiguration}
 * 做 {@code @ComponentScan} 与 primary 标记。</p>
 *
 * <p>SDK 不引入 Dubbo 运行时：{@code org.apache.dubbo:dubbo} 仍是 {@code provided}，
 * 缺少运行时时本配置整体跳过，由 starter 的 {@code TransportSelection} 在启动期快速失败。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-15
 */
@Configuration
@ConditionalOnClass(DubboReference.class)
@ConditionalOnProperty(prefix = "spark.iam-server.administration", name = "transport", havingValue = "dubbo")
public class AdministrationDubboClientAutoConfiguration {

    /**
     * 注册用户契约 Dubbo 适配器。
     *
     * @return 用户契约适配器
     */
    @Bean
    @ConditionalOnMissingBean
    @Primary
    public UserAdministrationOperations userAdministrationOperations() {
        return new DubboUserAdministrationOperations();
    }

    /**
     * 注册组织契约 Dubbo 适配器。
     *
     * @return 组织契约适配器
     */
    @Bean
    @ConditionalOnMissingBean
    @Primary
    public OrganizationAdministrationOperations organizationAdministrationOperations() {
        return new DubboOrganizationAdministrationOperations();
    }

    /**
     * 注册组织分组契约 Dubbo 适配器。
     *
     * @return 组织分组契约适配器
     */
    @Bean
    @ConditionalOnMissingBean
    @Primary
    public OrganizationGroupAdministrationOperations organizationGroupAdministrationOperations() {
        return new DubboOrganizationGroupAdministrationOperations();
    }

    /**
     * 注册岗位契约 Dubbo 适配器。
     *
     * @return 岗位契约适配器
     */
    @Bean
    @ConditionalOnMissingBean
    @Primary
    public StationAdministrationOperations stationAdministrationOperations() {
        return new DubboStationAdministrationOperations();
    }

    /**
     * 注册角色契约 Dubbo 适配器。
     *
     * @return 角色契约适配器
     */
    @Bean
    @ConditionalOnMissingBean
    @Primary
    public RoleAdministrationOperations roleAdministrationOperations() {
        return new DubboRoleAdministrationOperations();
    }

    /**
     * 注册角色权限契约 Dubbo 适配器。
     *
     * @return 角色权限契约适配器
     */
    @Bean
    @ConditionalOnMissingBean
    @Primary
    public RoleAuthorityAdministrationOperations roleAuthorityAdministrationOperations() {
        return new DubboRoleAuthorityAdministrationOperations();
    }

    /**
     * 注册菜单契约 Dubbo 适配器。
     *
     * @return 菜单契约适配器
     */
    @Bean
    @ConditionalOnMissingBean
    @Primary
    public MenuAdministrationOperations menuAdministrationOperations() {
        return new DubboMenuAdministrationOperations();
    }

    /**
     * 注册平台字典契约 Dubbo 适配器。
     *
     * @return 平台契约适配器
     */
    @Bean
    @ConditionalOnMissingBean
    @Primary
    public AreaAdministrationOperations areaAdministrationOperations() {
        return new DubboAreaAdministrationOperations();
    }

    @Bean
    @ConditionalOnMissingBean
    @Primary
    public DictionaryAdministrationOperations dictionaryAdministrationOperations() {
        return new DubboDictionaryAdministrationOperations();
    }

    /**
     * 注册受保护字段揭示契约 Dubbo 适配器。
     *
     * @return 揭示契约适配器
     */
    @Bean
    @ConditionalOnMissingBean
    @Primary
    public ProtectedFieldRevealAdministrationOperations protectedFieldRevealAdministrationOperations() {
        return new DubboProtectedFieldRevealAdministrationOperations();
    }

    /**
     * 注册定向单用户明文数据揭示契约 Dubbo 适配器。
     *
     * @return 定向揭示契约适配器
     */
    @Bean
    @ConditionalOnMissingBean
    @Primary
    public UserPlaintextDataAdministrationOperations userPlaintextDataAdministrationOperations() {
        return new DubboUserPlaintextDataAdministrationOperations();
    }

    /**
     * 注册受保护字段揭示审计契约 Dubbo 适配器。
     *
     * @return 揭示审计契约适配器
     */
    @Bean
    @ConditionalOnMissingBean
    @Primary
    public ProtectedFieldRevealAuditAdministrationOperations protectedFieldRevealAuditAdministrationOperations() {
        return new DubboProtectedFieldRevealAuditAdministrationOperations();
    }

    /**
     * 失败码翻译装配：宿主运行时提供带错误码的框架异常时生效。
     *
     * @author zhouxinlei
     * @since 2026-10-15
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "com.github.sparkzxl.core.support.BaseException")
    static class FailureTranslationConfiguration {

        /**
         * 注册契约 Bean 的失败翻译后置处理器。
         *
         * <p>声明为 {@code static} 以便在普通单例 Bean 实例化前完成注册，避免适配器逃过翻译。</p>
         *
         * @return 失败翻译后置处理器
         */
        @Bean
        static BeanPostProcessor administrationFailureTranslation() {
            return new AdministrationFailureTranslationBeanPostProcessor();
        }
    }
}
