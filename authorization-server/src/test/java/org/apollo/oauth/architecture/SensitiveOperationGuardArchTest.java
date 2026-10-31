package org.apollo.oauth.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaCall;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.Test;
import org.apollo.oauth.administration.shared.application.port.SensitiveOperationGuarded;
import org.apollo.oauth.administration.shared.application.port.SensitiveOperationGuardPort;

/**
 * 敏感操作守卫接线门禁（051 方案 §10）。
 *
 * <p>两条约束：标注 {@link SensitiveOperationGuarded} 的执行端点方法体必须调用
 * {@link SensitiveOperationGuardPort#requireExecutionPermission}（防漏接守卫）；
 * 注解声明的场景名必须是宿主注册表已登记的枚举名（防场景名漂移）。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
class SensitiveOperationGuardArchTest {

    private static final List<String> REGISTERED_SCENES =
            java.util.Arrays.stream(
                            org.apollo.oauth.iam.authorization.application.sensitive.SensitiveOperationType
                                    .values())
                    .map(Enum::name)
                    .collect(java.util.stream.Collectors.toList());

    @Test
    void guardedEndpointsMustInvokeTheExecutionGuard() {
        ClassFileImporter importer = new ClassFileImporter()
                .withImportOption(new ImportOption.DoNotIncludeTests());
        JavaClasses root = importer.importPackages("org.apollo.oauth");

        DescribedPredicate<JavaCall<?>> guardCall = new DescribedPredicate<JavaCall<?>>(
                "call SensitiveOperationGuardPort.requireExecutionPermission") {
            @Override
            public boolean test(JavaCall<?> call) {
                return SensitiveOperationGuardPort.class.getName()
                        .equals(call.getTargetOwner().getName())
                        && "requireExecutionPermission".equals(call.getTarget().getName());
            }
        };

        methods().that().areAnnotatedWith(SensitiveOperationGuarded.class)
                .should(callTheGuard(guardCall))
                .check(root);
    }

    @Test
    void guardedAnnotationsMustReferenceRegisteredScenes() {
        ClassFileImporter importer = new ClassFileImporter()
                .withImportOption(new ImportOption.DoNotIncludeTests());
        JavaClasses root = importer.importPackages("org.apollo.oauth");

        for (JavaMethod method : root.stream()
                .flatMap(javaClass -> javaClass.getMethods().stream())
                .collect(java.util.stream.Collectors.toList())) {
            if (!method.isAnnotatedWith(SensitiveOperationGuarded.class)) {
                continue;
            }
            String scene = method.tryGetAnnotationOfType(SensitiveOperationGuarded.class).get().value();
            org.junit.jupiter.api.Assertions.assertTrue(REGISTERED_SCENES.contains(scene),
                    "SensitiveOperationGuarded scene not registered: " + scene
                            + " on " + method.getFullName());
            org.junit.jupiter.api.Assertions.assertTrue(StringUtils.isNotBlank(scene),
                    "empty scene on " + method.getFullName());
        }
    }

    private static com.tngtech.archunit.lang.ArchCondition<JavaMethod> callTheGuard(
            DescribedPredicate<JavaCall<?>> guardCall) {
        return new com.tngtech.archunit.lang.ArchCondition<JavaMethod>(
                "invoke SensitiveOperationGuardPort.requireExecutionPermission") {
            @Override
            public void check(JavaMethod method, com.tngtech.archunit.lang.ConditionEvents events) {
                boolean found = method.getCallsFromSelf().stream().anyMatch(guardCall);
                if (!found) {
                    events.add(com.tngtech.archunit.lang.SimpleConditionEvent.violated(method,
                            "Guarded endpoint does not call requireExecutionPermission: "
                                    + method.getFullName()));
                }
            }
        };
    }
}
