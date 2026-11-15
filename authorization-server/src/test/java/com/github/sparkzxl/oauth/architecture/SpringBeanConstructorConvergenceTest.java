package com.github.sparkzxl.oauth.architecture;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import com.github.sparkzxl.oauth.bootstrap.IamServerApplication;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Controller;
import org.springframework.stereotype.Repository;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RestController;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

/**
 * SpringBeanConstructorConvergence测试。
 *
 * @author zhouxinlei
 * @since 2026-07-31
 */
@AnalyzeClasses(packagesOf = IamServerApplication.class)
class SpringBeanConstructorConvergenceTest {

    @ArchTest
    static final ArchRule springBeansHaveExactlyOneConstructor =
            classes()
                    .that().areAnnotatedWith(Component.class)
                    .or().areAnnotatedWith(Configuration.class)
                    .or().areAnnotatedWith(Service.class)
                    .or().areAnnotatedWith(Repository.class)
                    .or().areAnnotatedWith(Controller.class)
                    .or().areAnnotatedWith(RestController.class)
                    .should(haveExactlyOneConstructor());

    private static ArchCondition<JavaClass> haveExactlyOneConstructor() {
        return new ArchCondition<JavaClass>("have exactly one constructor") {
            @Override
            public void check(JavaClass javaClass, ConditionEvents events) {
                long constructors = javaClass.getConstructors().size();
                if (constructors != 1) {
                    events.add(SimpleConditionEvent.violated(javaClass,
                            javaClass.getSimpleName() + " has " + constructors
                                    + " constructors — use a static factory instead of extra constructors"));
                }
            }
        };
    }
}
