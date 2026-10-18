package org.apollo.integration.admin.dubbo;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import org.apollo.integration.admin.api.principal.access.MenuAdministrationOperations;
import org.apollo.integration.admin.api.principal.access.RoleAdministrationOperations;
import org.apollo.integration.admin.api.principal.access.RoleAuthorityAdministrationOperations;
import org.apollo.integration.admin.api.principal.enterprise.EnterpriseAdministrationOperations;
import org.apollo.integration.admin.api.principal.enterprise.EnterpriseAuthAdministrationOperations;
import org.apollo.integration.admin.api.principal.enterprise.EnterpriseCaAdministrationOperations;
import org.apollo.integration.admin.api.principal.enterprise.EnterpriseQualificationAdministrationOperations;
import org.apollo.integration.admin.api.principal.enterprise.EnterpriseSubjectAdministrationOperations;
import org.apollo.integration.admin.api.principal.user.UserAdministrationOperations;
import org.apollo.integration.admin.api.principal.access.UserRoleAdministrationOperations;
import org.apollo.integration.admin.api.principal.organization.OrganizationAdministrationOperations;
import org.apollo.integration.admin.api.principal.organization.OrganizationGroupAdministrationOperations;
import org.apollo.integration.admin.api.principal.organization.StationAdministrationOperations;
import org.apollo.integration.admin.api.platform.area.AreaAdministrationOperations;
import org.apollo.integration.admin.api.platform.dictionary.DictionaryAdministrationOperations;
import org.apollo.integration.admin.api.platform.protection.ProtectedFieldRevealAdministrationOperations;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 管理 Dubbo 适配器装配测试。
 *
 * <p>固化"dubbo 传输注册全部适配器、http 传输与缺失传输都不注册"，宿主因此只需提供 Dubbo 运行时，
 * 不再各自复制 {@code DubboAdministrationConfiguration}。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-15
 */
class AdministrationDubboClientAutoConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(AdministrationDubboClientAutoConfiguration.class));

    @Test
    void dubboTransportRegistersEveryAdapter() {
        runner.withPropertyValues("spark.iam-server.administration.transport=dubbo")
                .run(context -> {
                    assertThat(context).hasSingleBean(UserAdministrationOperations.class);
                    assertThat(context).hasSingleBean(org.apollo.integration.admin.api.principal.onboarding.EnterpriseOnboardingAdministrationOperations.class);
                    assertThat(context).hasSingleBean(UserRoleAdministrationOperations.class);
                    assertThat(context).hasSingleBean(OrganizationAdministrationOperations.class);
                    assertThat(context).hasSingleBean(OrganizationGroupAdministrationOperations.class);
                    assertThat(context).hasSingleBean(StationAdministrationOperations.class);
                    assertThat(context).hasSingleBean(EnterpriseAdministrationOperations.class);
                    assertThat(context).hasSingleBean(EnterpriseAuthAdministrationOperations.class);
                    assertThat(context).hasSingleBean(EnterpriseCaAdministrationOperations.class);
                    assertThat(context).hasSingleBean(EnterpriseQualificationAdministrationOperations.class);
                    assertThat(context).hasSingleBean(EnterpriseSubjectAdministrationOperations.class);
                    assertThat(context).hasSingleBean(RoleAdministrationOperations.class);
                    assertThat(context).hasSingleBean(RoleAuthorityAdministrationOperations.class);
                    assertThat(context).hasSingleBean(MenuAdministrationOperations.class);
                    assertThat(context).hasSingleBean(AreaAdministrationOperations.class);
                    assertThat(context).hasSingleBean(DictionaryAdministrationOperations.class);
                    assertThat(context).hasSingleBean(ProtectedFieldRevealAdministrationOperations.class);
                    assertThat(context).hasSingleBean(org.apollo.integration.admin.api.platform.protection.ProtectedFieldRevealAuditAdministrationOperations.class);
                    // 适配器 Bean 会被失败翻译后置处理器包装，因此对外是契约接口代理。
                    assertThat(Proxy.isProxyClass(context.getBean(UserAdministrationOperations.class).getClass()))
                            .isTrue();
                });
    }

    @Test
    void httpTransportDoesNotRegisterDubboAdapters() {
        runner.withPropertyValues("spark.iam-server.administration.transport=http")
                .run(context -> {
                    assertThat(context).doesNotHaveBean(UserAdministrationOperations.class);
                    assertThat(context).doesNotHaveBean(ProtectedFieldRevealAdministrationOperations.class);
                });
    }

    @Test
    void missingTransportDoesNotRegisterDubboAdapters() {
        runner.run(context -> assertThat(context).doesNotHaveBean(UserAdministrationOperations.class));
    }

    @Test
    void userDefinedAdapterWinsOverSdkDefault() {
        UserAdministrationOperations custom = userContractStub();
        runner.withPropertyValues("spark.iam-server.administration.transport=dubbo")
                .withBean("userAdministrationOperations", UserAdministrationOperations.class, () -> custom)
                .run(context -> {
                    assertThat(context).hasSingleBean(UserAdministrationOperations.class);
                    assertThat(context).hasSingleBean(org.apollo.integration.admin.api.principal.onboarding.EnterpriseOnboardingAdministrationOperations.class);
                    // 自定义 Bean 优先：命中自定义实现（其后置处理包装同样生效），而不是 SDK 的 Dubbo 适配器。
                    assertThatThrownBy(
                                    () -> context.getBean(UserAdministrationOperations.class).getUserById(1L))
                            .isInstanceOf(IllegalStateException.class)
                            .hasMessage("custom-stub");
                });
    }

    private static UserAdministrationOperations userContractStub() {
        InvocationHandler handler = new InvocationHandler() {
            @Override
            public Object invoke(Object proxy, Method method, Object[] args) {
                if (method.getDeclaringClass() == Object.class) {
                    return method.getName().equals("toString") ? "UserContractStub" : null;
                }
                throw new IllegalStateException("custom-stub");
            }
        };
        return (UserAdministrationOperations) Proxy.newProxyInstance(
                AdministrationDubboClientAutoConfigurationTest.class.getClassLoader(),
                new Class<?>[]{UserAdministrationOperations.class}, handler);
    }
}
