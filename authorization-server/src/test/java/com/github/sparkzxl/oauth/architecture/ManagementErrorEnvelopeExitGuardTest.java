package com.github.sparkzxl.oauth.architecture;

import com.github.sparkzxl.core.base.result.R;
import com.tngtech.archunit.core.domain.JavaCall;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * 管理面错误响应出口守卫（错误处理轻量化 P1 §4.7）。
 *
 * <p>管理面错误信封（R.fail / R.failDetail）只能由 {@code bootstrap.support.advice} 的
 * 统一异常处理构造：Service 抛异常 → GlobalExceptionHandler 出口。控制器/应用层/领域层
 * 自行构造失败信封会形成绕开统一出口与审计口径的第三出口，本规则把该漂移挡在构建期。
 * 目标类精确限定为 R 的静态工厂，不受领域层同名方法（如 OssPublicationWorker.fail）影响；
 * BFF（user-web-bff）按其 package-info 约定自成一套，不在本守卫范围。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-27
 */
@AnalyzeClasses(packages = "com.github.sparkzxl.oauth", importOptions = ImportOption.DoNotIncludeTests.class)
public class ManagementErrorEnvelopeExitGuardTest {

    @ArchTest
    static final ArchRule errorEnvelopeIsOnlyBuiltByUnifiedAdvice =
            noClasses().that()
                    .resideOutsideOfPackage("com.github.sparkzxl.oauth.bootstrap.support.advice..")
                    .and().resideInAPackage("com.github.sparkzxl.oauth..")
                    .should(notBuildErrorEnvelope())
                    .because("管理面失败信封只能由 bootstrap.support.advice 统一构造；"
                            + "其余层应抛异常交由 GlobalExceptionHandler 出口");

    private static ArchCondition<JavaClass> notBuildErrorEnvelope() {
        return new ArchCondition<JavaClass>("不在统一异常处理之外构造 R 失败信封") {
            @Override
            public void check(JavaClass clazz, ConditionEvents events) {
                for (JavaCall<?> call : clazz.getMethodCallsFromSelf()) {
                    String methodName = call.getTarget().getName();
                    if (call.getTargetOwner().isEquivalentTo(R.class)
                            && ("fail".equals(methodName) || "failDetail".equals(methodName))) {
                        events.add(SimpleConditionEvent.violated(clazz,
                                clazz.getName() + " 在 " + call.getSourceCodeLocation()
                                        + " 直接构造 R 失败信封"));
                    }
                }
            }
        };
    }
}
