package com.github.sparkzxl.oauth.architecture;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * 企业退役边界守卫。
 *
 * <p>2026-10-26 最终口径：仅保留 {@code sys_enterprise}（企业管理）与 {@code sys_enterprise_ca}（CA 认证链路）；
 * {@code sys_enterprise_auth}、{@code sys_enterprise_qualification}、{@code sys_enterprise_subject}
 * 三张表的 SDK 契约面与 HTTP 管理面全部退役（数据库退役脚本见 {@code scripts/sql/v2/0007}）。
 * 本测试防止 SDK 契约、适配器与三张表管理面被重新引入。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-25
 */
@AnalyzeClasses(packages = {"com.github.sparkzxl.oauth", "com.github.sparkzxl.integration.admin"},
        importOptions = ImportOption.DoNotIncludeTests.class)
public class EnterpriseSurfaceRetiredBoundaryTest {

    /**
     * administration-api 仅保留 {@code principal.enterprise.ref.EnterpriseRef}（RBAC0 引用契约所需）。
     */
    @ArchTest
    static final ArchRule administrationApiKeepsOnlyEnterpriseRefType = noClasses()
            .that(new DescribedPredicate<JavaClass>("reside in retired enterprise contract packages") {
                @Override
                public boolean test(JavaClass input) {
                    String pkg = input.getPackageName();
                    return pkg.startsWith("com.github.sparkzxl.integration.admin.api.principal.enterprise.")
                            && !pkg.startsWith("com.github.sparkzxl.integration.admin.api.principal.enterprise.ref");
                }
            })
            .should(new ArchCondition<JavaClass>("not exist") {
                @Override
                public void check(JavaClass clazz, ConditionEvents events) {
                    events.add(SimpleConditionEvent.violated(clazz,
                            clazz.getName() + " 属于已退役的企业 SDK 契约"));
                }
            })
            .because("企业 SDK 契约已退役（031 计划），仅保留 ref.EnterpriseRef 供 RBAC0 引用契约使用")
            .allowEmptyShould(true);

    /**
     * 企业与企业入驻的 SDK Operations 契约、Dubbo/HTTP 适配器不再存在；
     * 仅 `/admin/enterprise` 与 `/admin/enterprise-ca` 管理 Controller 属保留面，不受本规则约束。
     */
    @ArchTest
    static final ArchRule noEnterpriseOperationsOrInterfacesRemain = noClasses()
            .that().haveNameMatching(".*(Enterprise|Onboarding)(.*Operations|.*DubboImpl|.*AdministrationOperationsHttpController)")
            .and(new com.tngtech.archunit.base.DescribedPredicate<JavaClass>("not an admin management controller") {
                @Override
                public boolean test(JavaClass input) {
                    String name = input.getSimpleName();
                    return !(name.equals("EnterpriseController") || name.equals("EnterpriseCaController"));
                }
            })
            .should(new ArchCondition<JavaClass>("not exist") {
                @Override
                public void check(JavaClass clazz, ConditionEvents events) {
                    events.add(SimpleConditionEvent.violated(clazz,
                            clazz.getName() + " 属于已退役的企业 SDK 接口面"));
                }
            })
            .because("企业 SDK Operations 与其 Dubbo/HTTP 适配器已整体退役")
            .allowEmptyShould(true);

    /**
     * 三张退役企业表（认证/资质/主体）的管理面类型不再存在：
     * Controller/Service/Convert/Repository/Entity/Mapper/DTO/VO 及枚举均按 031 口径退役，
     * 仅保留 sys_enterprise 与 sys_enterprise_ca 对应类型。
     */
    @ArchTest
    static final ArchRule noRetiredEnterpriseTableSurfaceRemains = noClasses()
            .that().haveNameMatching(
                    ".*(EnterpriseAuth|EnterpriseQualification|EnterpriseSubject|EnterpriseAndQualification).*")
            .should(new ArchCondition<JavaClass>("not exist") {
                @Override
                public void check(JavaClass clazz, ConditionEvents events) {
                    events.add(SimpleConditionEvent.violated(clazz,
                            clazz.getName() + " 属于已退役的企业三张表管理面"));
                }
            })
            .because("sys_enterprise_auth/sys_enterprise_qualification/sys_enterprise_subject 三张表管理面已退役，"
                    + "仅保留 sys_enterprise 与 sys_enterprise_ca")
            .allowEmptyShould(true);

    /**
     * 服务端管理面代码不得依赖企业 SDK 契约包（ref 除外）。
     */
    @ArchTest
    static final ArchRule serverDoesNotDependOnRetiredEnterpriseContracts = noClasses()
            .that().resideInAPackage("com.github.sparkzxl.oauth..")
            .should().dependOnClassesThat(new DescribedPredicate<JavaClass>(
                    "reside in retired enterprise contract packages") {
                @Override
                public boolean test(JavaClass input) {
                    String pkg = input.getPackageName();
                    return pkg.startsWith("com.github.sparkzxl.integration.admin.api.principal.enterprise.")
                            && !pkg.startsWith("com.github.sparkzxl.integration.admin.api.principal.enterprise.ref");
                }
            })
            .because("企业仅保留 HTTP 管理面，服务端不得重新引用已退役的 SDK 契约");
}
