package com.github.sparkzxl.oauth.architecture;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import javax.servlet.Filter;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

/**
 * 异常、全局异常处理、拦截器与过滤器落位守卫。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@AnalyzeClasses(
        packages = {"com.github.sparkzxl.oauth", "com.github.sparkzxl.integration", "com.github.sparkzxl.security.keyring"},
        importOptions = ImportOption.DoNotIncludeTests.class)
public class CrossCuttingPlacementArchitectureTest {

    private static final String ADVICE_ALLOWED =
            "(com\\.github\\.sparkzxl\\.oauth\\.bootstrap\\.support\\.advice(\\..*)?)"
                    + "|(com\\.github\\.sparkzxl\\.oauth\\.bff\\.interfaces\\.advice(\\..*)?)";
    private static final String EXCEPTION_ALLOWED =
            "(com\\.github\\.sparkzxl\\.oauth\\.administration\\.shared\\.contract(\\..*)?)"
                    + "|(com\\.github\\.sparkzxl\\.integration\\.admin\\.api\\.shared(\\..*)?)"
                    + "|(com\\.github\\.sparkzxl\\.oauth\\..*\\.application\\.exception(\\..*)?)"
                    + "|(com\\.github\\.sparkzxl\\.oauth\\..*\\.domain\\.(exception|model)(\\..*)?)"
                    + "|(com\\.github\\.sparkzxl\\.oauth\\..*\\.infrastructure(\\..*)?)"
                    + "|(com\\.github\\.sparkzxl\\.oauth\\.bff\\.(application|domain|infrastructure)(\\..*)?)"
                    + "|(com\\.github\\.sparkzxl\\.oauth\\.sharedkernel(\\..*)?)"
                    + "|(com\\.github\\.sparkzxl\\.security\\.keyring\\.(api|infrastructure)(\\..*)?)"
                    + "|(com\\.github\\.sparkzxl\\.integration(\\..*)?)";
    private static final String INTERCEPTOR_ALLOWED =
            "(com\\.github\\.sparkzxl\\.oauth\\..*\\.infrastructure\\.(security|interceptor)(\\..*)?)"
                    + "|(com\\.github\\.sparkzxl\\.oauth\\.bootstrap\\.interceptor(\\..*)?)";
    private static final String FILTER_ALLOWED =
            "(com\\.github\\.sparkzxl\\.oauth\\..*\\.infrastructure\\.(security|context|filter)(\\..*)?)";
    private static final String WEB_CONFIGURER_ALLOWED =
            "(com\\.github\\.sparkzxl\\.oauth\\.bootstrap\\.config(\\..*)?)"
                    + "|(com\\.github\\.sparkzxl\\.oauth\\.bff\\.infrastructure\\.config(\\..*)?)";

    @ArchTest
    static final ArchRule adviceClassesResideInAssemblyOrInterfacesAdvice =
            classes().that()
                    .areAnnotatedWith(RestControllerAdvice.class)
                    .or()
                    .areAnnotatedWith(ControllerAdvice.class)
                    .should(resideIn(ADVICE_ALLOWED, "异常 advice"));

    @ArchTest
    static final ArchRule exceptionClassesResideInLayerOrContractPackages =
            classes().that()
                    .areAssignableTo(Throwable.class)
                    .and()
                    .haveSimpleNameEndingWith("Exception")
                    .and()
                    .resideInAPackage("com.github.sparkzxl..")
                    .should(resideIn(EXCEPTION_ALLOWED, "异常类型"));

    @ArchTest
    static final ArchRule throwableClassesCarryRecognizableSuffix =
            classes().that()
                    .areAssignableTo(Throwable.class)
                    .and()
                    .resideInAnyPackage(
                            "com.github.sparkzxl.oauth..",
                            "com.github.sparkzxl.integration..",
                            "com.github.sparkzxl.security.keyring..")
                    .should(haveRecognizableThrowableSuffix());

    @ArchTest
    static final ArchRule interceptorImplementationsFollowTheirBoundary =
            classes().that()
                    .areAssignableTo(HandlerInterceptor.class)
                    .and()
                    .resideInAPackage("com.github.sparkzxl..")
                    .should(resideIn(INTERCEPTOR_ALLOWED, "拦截器实现"));

    @ArchTest
    static final ArchRule filterImplementationsFollowTheirBoundary =
            classes().that()
                    .areAssignableTo(Filter.class)
                    .and()
                    .resideInAPackage("com.github.sparkzxl..")
                    .should(resideIn(FILTER_ALLOWED, "过滤器实现"));

    @ArchTest
    static final ArchRule webMvcConfigurersResideInConfigPackages =
            classes().that()
                    .areAssignableTo(WebMvcConfigurer.class)
                    .and()
                    .resideInAPackage("com.github.sparkzxl..")
                    .should(resideIn(WEB_CONFIGURER_ALLOWED, "WebMvcConfigurer"));

    private static ArchCondition<JavaClass> resideIn(String allowedPattern, String description) {
        return new ArchCondition<JavaClass>("位于 " + description + " 允许的目录契约内") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                String packageName = item.getPackageName();
                if (!packageName.matches(allowedPattern)) {
                    events.add(
                            SimpleConditionEvent.violated(
                                    item,
                                    description
                                            + " 不符合目录契约，实际为 "
                                            + packageName
                                            + "（"
                                            + item.getFullName()
                                            + "）"));
                }
            }
        };
    }

    private static ArchCondition<JavaClass> haveRecognizableThrowableSuffix() {
        return new ArchCondition<JavaClass>("类名以 Exception 或 Error 结尾") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                String name = item.getSimpleName();
                if (!name.endsWith("Exception") && !name.endsWith("Error")) {
                    events.add(
                            SimpleConditionEvent.violated(
                                    item,
                                    "Throwable 类必须以 Exception 或 Error 结尾，实际为 "
                                            + item.getFullName()));
                }
            }
        };
    }
}
