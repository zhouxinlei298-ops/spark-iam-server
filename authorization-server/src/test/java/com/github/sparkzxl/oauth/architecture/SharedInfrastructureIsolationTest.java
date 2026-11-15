package com.github.sparkzxl.oauth.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * 共享内核与 Web BFF 的编译/部署边界。
 *
 * <p>{@code user-web-bff} 是独立的部署单元，{@code iam.shared} 与 {@code administration.shared}
 * 不得借用它的会话类型与租户信任 Header（{@code com.github.sparkzxl.oauth.bff..}）。这是编译与部署事实，
 * 与限界上下文划分无关。</p>
 *
 * <p>2026-09-14 决定：原先另外四条“shared 不得反向依赖业务子域”的规则按减法移除——它们镜像的是
 * 分层叙述而非部署事实，且真正有风险的跨边界债（授权运行时直读 Administration 持久化、
 * Administration 反向进入 protocol/interaction）已由 {@link StageOneArchitectureGuardTest}
 * 以“白名单 + 只减不增”的方式约束。</p>
 *
 * <p>Test classes are excluded via {@link ImportOption.DoNotIncludeTests} so that unit tests may
 * wire concrete subdomain implementations directly.</p>
 *
 * @author zhouxinlei
 * @since 2026-09-12
 */
@AnalyzeClasses(packages = "com.github.sparkzxl.oauth", importOptions = ImportOption.DoNotIncludeTests.class)
public class SharedInfrastructureIsolationTest {

    @ArchTest
    static final ArchRule sharedPackagesMustNotDependOnTheWebBff =
            noClasses().that().resideInAnyPackage(
                            "com.github.sparkzxl.oauth.iam.shared..",
                            "com.github.sparkzxl.oauth.administration.shared..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage("com.github.sparkzxl.oauth.bff..")
                    .because("Web BFF 会话与租户信任 Header 属于 BFF 边界，共享内核不能借用它的类型");
}
