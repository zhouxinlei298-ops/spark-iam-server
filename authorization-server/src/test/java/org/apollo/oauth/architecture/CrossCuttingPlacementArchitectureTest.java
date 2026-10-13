package org.apollo.oauth.architecture;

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
        packages = {"org.apollo.oauth", "org.apollo.integration", "org.apollo.security.keyring"},
        importOptions = ImportOption.DoNotIncludeTests.class)
public class CrossCuttingPlacementArchitectureTest {

    private static final String ADVICE_ALLOWED =
            "(org\\.apollo\\.oauth\\.bootstrap\\.support\\.advice(\\..*)?)"
                    + "|(org\\.apollo\\.oauth\\.bff\\.interfaces\\.advice(\\..*)?)";
    private static final String EXCEPTION_ALLOWED =
            "(org\\.apollo\\.oauth\\.administration\\.shared\\.contract(\\..*)?)"
                    + "|(org\\.apollo\\.oauth\\.administration\\.api\\.shared(\\..*)?)"
                    + "|(org\\.apollo\\.oauth\\..*\\.application\\.exception(\\..*)?)"
                    + "|(org\\.apollo\\.oauth\\..*\\.domain\\.(exception|model)(\\..*)?)"
                    + "|(org\\.apollo\\.oauth\\..*\\.infrastructure(\\..*)?)"
                    + "|(org\\.apollo\\.oauth\\.bff\\.(application|domain|infrastructure)(\\..*)?)"
                    + "|(org\\.apollo\\.oauth\\.sharedkernel(\\..*)?)"
                    + "|(org\\.apollo\\.security\\.keyring\\.(api|infrastructure)(\\..*)?)"
                    + "|(org\\.apollo\\.integration(\\..*)?)";
    private static final String INTERCEPTOR_ALLOWED =
            "(org\\.apollo\\.oauth\\..*\\.infrastructure\\.(security|interceptor)(\\..*)?)"
                    + "|(org\\.apollo\\.oauth\\.bootstrap\\.interceptor(\\..*)?)";
    private static final String FILTER_ALLOWED =
            "(org\\.apollo\\.oauth\\..*\\.infrastructure\\.(security|context|filter)(\\..*)?)";
    private static final String WEB_CONFIGURER_ALLOWED =
            "(org\\.apollo\\.oauth\\.bootstrap\\.config(\\..*)?)"
                    + "|(org\\.apollo\\.oauth\\.bff\\.infrastructure\\.config(\\..*)?)";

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
                    .resideInAPackage("org.apollo..")
                    .should(resideIn(EXCEPTION_ALLOWED, "异常类型"));

    @ArchTest
    static final ArchRule throwableClassesCarryRecognizableSuffix =
            classes().that()
                    .areAssignableTo(Throwable.class)
                    .and()
                    .resideInAnyPackage(
                            "org.apollo.oauth..",
                            "org.apollo.integration..",
                            "org.apollo.security.keyring..")
                    .should(haveRecognizableThrowableSuffix());

    @ArchTest
    static final ArchRule interceptorImplementationsFollowTheirBoundary =
            classes().that()
                    .areAssignableTo(HandlerInterceptor.class)
                    .and()
                    .resideInAPackage("org.apollo..")
                    .should(resideIn(INTERCEPTOR_ALLOWED, "拦截器实现"));

    @ArchTest
    static final ArchRule filterImplementationsFollowTheirBoundary =
            classes().that()
                    .areAssignableTo(Filter.class)
                    .and()
                    .resideInAPackage("org.apollo..")
                    .should(resideIn(FILTER_ALLOWED, "过滤器实现"));

    @ArchTest
    static final ArchRule webMvcConfigurersResideInConfigPackages =
            classes().that()
                    .areAssignableTo(WebMvcConfigurer.class)
                    .and()
                    .resideInAPackage("org.apollo..")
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
