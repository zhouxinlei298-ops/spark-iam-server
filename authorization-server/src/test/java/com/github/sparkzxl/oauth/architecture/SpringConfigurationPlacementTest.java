package com.github.sparkzxl.oauth.architecture;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

/**
 * <p>
 * Spring 装配与配置绑定类的落位守卫
 * </p>
 * <p>
 * {@code @Configuration}/{@code @ConfigurationProperties} 属于外部配置适配与进程装配，不是应用用例，
 * 只能落在 {@code infrastructure} 子域层或 {@code bootstrap} 装配层。落在 {@code application}/{@code interfaces}
 * 会制造"应用层依赖部署配置"的假象，也会让配置类混进 Service 目录长期无人发现。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-23 00:00:00
 */
@AnalyzeClasses(packages = "com.github.sparkzxl.oauth", importOptions = ImportOption.DoNotIncludeTests.class)
public class SpringConfigurationPlacementTest {

    private static final String CONFIGURATION_ANNOTATION = "org.springframework.context.annotation.Configuration";
    private static final String PROPERTIES_ANNOTATION =
            "org.springframework.boot.context.properties.ConfigurationProperties";
    private static final String INFRASTRUCTURE = "..infrastructure..";
    private static final String BOOTSTRAP = "..bootstrap..";

    /**
     * 禁止 {@code @Configuration} 落在 infrastructure/bootstrap 之外的子域层。
     */
    @ArchTest
    static final ArchRule configurationClassesResideInInfrastructureOrBootstrap =
            classes().that().areAnnotatedWith(CONFIGURATION_ANNOTATION)
                    .should(resideInInfrastructureOrBootstrap("@Configuration"));

    /**
     * 禁止 {@code @ConfigurationProperties} 落在 infrastructure/bootstrap 之外的子域层。
     */
    @ArchTest
    static final ArchRule configurationPropertiesClassesResideInInfrastructureOrBootstrap =
            classes().that().areAnnotatedWith(PROPERTIES_ANNOTATION)
                    .should(resideInInfrastructureOrBootstrap("@ConfigurationProperties"));

    /**
     * 断言类型位于 infrastructure 或 bootstrap 包内
     *
     * @param annotationName 触发本规则的注解名，用于失败信息
     * @return 落位条件
     */
    private static ArchCondition<JavaClass> resideInInfrastructureOrBootstrap(String annotationName) {
        return new ArchCondition<JavaClass>("位于 infrastructure 或 bootstrap 包内") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                String packageName = item.getPackageName();
                if (!packageName.contains(".infrastructure") && !packageName.contains(".bootstrap")) {
                    events.add(SimpleConditionEvent.violated(item,
                            annotationName + " 必须落在 infrastructure 或 bootstrap 层，实际为 " + packageName));
                }
            }
        };
    }
}
