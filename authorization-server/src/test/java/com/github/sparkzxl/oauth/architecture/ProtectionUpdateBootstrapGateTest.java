package com.github.sparkzxl.oauth.architecture;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaCodeUnit;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import com.github.sparkzxl.oauth.protection.application.port.UserCenterProtectionOperations;
import com.github.sparkzxl.oauth.protection.application.port.ProtectedProjectionLifecycle;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * <p>
 * 保护更新投影引导门守卫
 * </p>
 *
 * <p>SDK 的 {@code ProtectionTransactionOperations.update} 对「有输入但无投影」的字段
 * fail-closed（projection is missing）。空字段从未建投影，首次写入真实值时必须由调用方
 * 先判定投影完整性并路由到 save 引导分支（2026-10-27 用户邮箱 422 的同类根因）。
 * 本守卫锁定约定：业务代码中每个调用 {@link UserCenterProtectionOperations#update} 的方法，
 * 必须在同一方法内先执行投影引导判定——调用 {@code requiresProjectionBootstrap}
 * 或直接调用 {@link ProtectedProjectionLifecycle#findFieldCodes}；受保护字段恒空的
 * 自服务资料更新也显式设门以锁定契约。适配器自身（com.github.sparkzxl.oauth.protection..）
 * 是实现链路，不计入。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-28
 */
@AnalyzeClasses(packages = "com.github.sparkzxl.oauth", importOptions = ImportOption.DoNotIncludeTests.class)
class ProtectionUpdateBootstrapGateTest {

    /**
     * 未设门的存量调用点清单（2026-10-28 EnterpriseServiceImpl 补齐引导分支后已清零）。
     * 新违例不允许进清单：直接失败；若确需登记，必须给出修复条件并同步更新本注释。
     */
    private static final Set<String> EXPLICIT_DEBT = Collections.emptySet();

    /** 调用点数量下限：回落说明守卫已空转（接口改名、调用形态变化等），必须回到本测试修正。 */
    private static final int MIN_CALL_SITES = 5;

    @ArchTest
    static final ArchRule updateCallSitesMustRunProjectionBootstrapGateFirst = ArchRuleDefinition.methods()
            .that(callUserCenterProtectionUpdate())
            .should(beGuardedByProjectionBootstrapGate())
            .because("update 对无投影字段 fail-closed：空字段首次写入真实值时若不先经 requiresProjectionBootstrap "
                    + "判定路由到 save 引导分支，会以 protected field projection is missing 失败");

    @ArchTest
    void explicitDebtMustMatchRealityAndGuardMustNotGoVacuous(JavaClasses classes) {
        Set<String> callSites = new TreeSet<>();
        Set<String> ungated = new TreeSet<>();
        for (JavaClass clazz : classes) {
            for (JavaMethod method : clazz.getMethods()) {
                if (!isBusinessCallSite(method)) {
                    continue;
                }
                callSites.add(method.getFullName());
                if (!methodCalls(method).stream().anyMatch(ProtectionUpdateBootstrapGateTest::isGateCall)) {
                    ungated.add(method.getFullName());
                }
            }
        }
        assertThat(callSites).hasSizeGreaterThanOrEqualTo(MIN_CALL_SITES);
        // 债务清单必须与实际违例一致：新增违例不能静默进基线，已修复的债必须移除。
        assertThat(ungated).containsExactlyInAnyOrderElementsOf(EXPLICIT_DEBT);
    }

    private static com.tngtech.archunit.base.DescribedPredicate<JavaMethod> callUserCenterProtectionUpdate() {
        return new com.tngtech.archunit.base.DescribedPredicate<JavaMethod>("调用 UserCenterProtectionOperations.update") {
            @Override
            public boolean test(JavaMethod method) {
                return isBusinessCallSite(method);
            }
        };
    }

    private static ArchCondition<JavaMethod> beGuardedByProjectionBootstrapGate() {
        return new ArchCondition<JavaMethod>("在同一方法内先执行投影引导判定") {
            @Override
            public void check(JavaMethod method, ConditionEvents events) {
                boolean gated = methodCalls(method).stream().anyMatch(ProtectionUpdateBootstrapGateTest::isGateCall);
                boolean allowed = gated || EXPLICIT_DEBT.contains(method.getFullName());
                String detail = gated
                        ? "已设投影引导门"
                        : "缺少投影引导门（requiresProjectionBootstrap / ProtectedProjectionLifecycle.findFieldCodes），"
                                + "空字段首次写入会以 projection is missing 失败";
                events.add(new SimpleConditionEvent(method, allowed, method.getFullName() + " " + detail));
            }
        };
    }

    /** 业务调用点：非适配器包内的方法直接调用 UserCenterProtectionOperations.update。 */
    private static boolean isBusinessCallSite(JavaCodeUnit codeUnit) {
        if (codeUnit.getOwner().getPackageName().startsWith("com.github.sparkzxl.oauth.protection")) {
            return false;
        }
        return methodCalls(codeUnit).stream().anyMatch(ProtectionUpdateBootstrapGateTest::targetsProtectionUpdate);
    }

    private static boolean targetsProtectionUpdate(JavaMethodCall call) {
        return "update".equals(call.getTarget().getName())
                && call.getTarget().getOwner().isAssignableTo(UserCenterProtectionOperations.class);
    }

    private static boolean isGateCall(JavaMethodCall call) {
        if ("requiresProjectionBootstrap".equals(call.getTarget().getName())) {
            return true;
        }
        return "findFieldCodes".equals(call.getTarget().getName())
                && call.getTarget().getOwner().isEquivalentTo(ProtectedProjectionLifecycle.class);
    }

    private static List<JavaMethodCall> methodCalls(JavaCodeUnit codeUnit) {
        return codeUnit.getAccessesFromSelf().stream()
                .filter(JavaMethodCall.class::isInstance)
                .map(JavaMethodCall.class::cast)
                .collect(Collectors.toList());
    }
}
