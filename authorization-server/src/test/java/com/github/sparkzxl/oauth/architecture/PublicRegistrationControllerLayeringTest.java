package com.github.sparkzxl.oauth.architecture;

import java.io.IOException;
import java.lang.reflect.Field;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import com.github.sparkzxl.oauth.administration.principal.interfaces.http.PublicAccountBrowserAccess;
import com.github.sparkzxl.oauth.administration.principal.application.service.PublicRegistrationApplicationService;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter.PublicAccountClientAddressResolver;
import com.github.sparkzxl.oauth.administration.principal.interfaces.http.PublicRegistrationController;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantAuthPolicyApplicationService;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantLoginPolicyApplicationService;
import com.github.sparkzxl.oauth.administration.authentication.interfaces.PublicTenantAuthPolicyController;
import com.github.sparkzxl.oauth.administration.authentication.interfaces.TenantLoginPolicyController;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.oauth.administration.shared.application.port.RequestContextScope;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * <p>
 * 匿名注册接口分层架构守卫测试
 * </p>
 * <p>
 * 防止匿名注册流程重新把仓储、密码工具或流程状态注入接口层，保证 Controller 保持 HTTP 适配职责。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-27 00:00:00
 */
class PublicRegistrationControllerLayeringTest {

    /**
     * 验证接口层只依赖匿名注册聚合应用服务、HTTP 客户端地址适配器与请求上下文作用域端口。
     *
     * @throws IOException 读取源码失败时抛出
     */
    @Test
    void controllerOnlyDependsOnAggregatedApplicationService() throws IOException {
        Class<PublicRegistrationController> controllerType = PublicRegistrationController.class;
        assertThat(controllerType.getDeclaredFields())
                .extracting(Field::getType)
                .containsExactly(PublicRegistrationApplicationService.class,
                        PublicAccountClientAddressResolver.class,
                        RequestContextScope.class, PublicAccountBrowserAccess.class);
        assertThat(controllerType.getConstructors())
                .singleElement()
                .satisfies(constructor -> assertThat(constructor.getParameterTypes())
                        .containsExactly(PublicRegistrationApplicationService.class,
                                PublicAccountClientAddressResolver.class,
                                RequestContextScope.class, PublicAccountBrowserAccess.class));
        assertThat(source(controllerType))
                .doesNotContain(".domain.repository.")
                .doesNotContain(".infrastructure.entity.")
                .doesNotContain(".infrastructure.repository.")
                .doesNotContain("PasswordUtils")
                .doesNotContain("stateStore")
                .doesNotContain("rateLimiter");
    }

    /**
     * 验证本期租户策略接口只依赖应用服务与请求上下文读取端口，且策略值不散落在接口层。
     *
     * @throws IOException 读取源码失败时抛出
     */
    @Test
    void tenantPolicyControllersOnlyDependOnApplicationServices() throws IOException {
        assertThinController(TenantLoginPolicyController.class, TenantLoginPolicyApplicationService.class,
                com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuardPort.class,
                CurrentTenantProvider.class);
        assertThinController(PublicTenantAuthPolicyController.class, TenantAuthPolicyApplicationService.class);
        assertThat(source(TenantLoginPolicyController.class))
                .doesNotContain("\"DISABLED\"")
                .doesNotContain("\"SELF_SERVICE\"")
                .doesNotContain("\"INVITE_ONLY\"")
                .doesNotContain("\"APPROVAL_REQUIRED\"")
                .doesNotContain("\"password\"")
                .doesNotContain("\"email\"")
                .doesNotContain("\"phone\"")
                .doesNotContain("\"social\"");
        assertThat(source(PublicTenantAuthPolicyController.class))
                .doesNotContain("\"SELF_SERVICE\"")
                .doesNotContain("\"APPROVAL_REQUIRED\"");
    }

    /**
     * 断言指定 Controller 只依赖应用服务与显式声明的应用层端口
     *
     * @param controllerType Controller 类型
     * @param expectedTypes  允许的依赖类型，第一项为应用服务
     */
    private static void assertThinController(Class<?> controllerType, Class<?>... expectedTypes) {
        assertThat(controllerType.getDeclaredFields())
                .extracting(Field::getType)
                .containsExactly(expectedTypes);
        assertThat(controllerType.getConstructors())
                .singleElement()
                .satisfies(constructor -> assertThat(constructor.getParameterTypes())
                        .containsExactly(expectedTypes));
        assertThat(controllerType.getConstructors()).hasSize(1);
    }

    /**
     * 读取生产源码内容
     *
     * @param type 生产类型
     * @return 源码文本
     * @throws IOException 源码不可读时抛出
     */
    private static String source(Class<?> type) throws IOException {
        String packagePath = type.getPackage().getName().replace('.', '/');
        Path source = sourceRoot().resolve(packagePath).resolve(type.getSimpleName() + ".java");
        return new String(Files.readAllBytes(source), StandardCharsets.UTF_8);
    }

    /**
     * 从测试输出目录反推当前 Maven 模块源码根目录
     *
     * @return 生产源码根目录
     */
    private static Path sourceRoot() {
        try {
            Path testClasses = Paths.get(PublicRegistrationControllerLayeringTest.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI()).toAbsolutePath().normalize();
            Path moduleRoot = testClasses.getParent().getParent();
            Path sourceRoot = moduleRoot.resolve("src/main/java");
            assertThat(Files.isDirectory(sourceRoot))
                    .as("authorization-server production source root")
                    .isTrue();
            return sourceRoot;
        } catch (URISyntaxException exception) {
            throw new IllegalStateException("无法反推 authorization-server 源码根目录", exception);
        }
    }
}
