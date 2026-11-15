package com.github.sparkzxl.oauth.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.library.freeze.FreezingArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * fastjson 回流守卫（057）。
 *
 * <p>第一方代码（含 classpath 上的 sparkzxl 框架 jar 与 spark-iam 模块 jar）禁止依赖
 * com.alibaba.fastjson：fastjson 终态定位是「仅供 JustAuth 1.16.7 的被隔离传递依赖 +
 * BOM 钉版」，JSON 一律走 Jackson（Spring MVC ObjectMapper / JsonUtils.getJson()）。</p>
 *
 * <p>057 M0 先行合入时存量（本仓 41 main + 12 test、sparkzxl-core json/impl/fastjson 整包、
 * Excel 散点、spark-iam justauth）尚未迁移，规则经 {@link FreezingArchRule} 冻结存量：
 * 仅对新增 fastjson 依赖立即报红（防并行开发回灌）；随 M1→M4 逐里程碑烧减，
 * M4 完成后删除冻结 store（{@code authorization-server/archunit_violations/}），
 * 本规则即成为绝对守卫。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-15
 */
@AnalyzeClasses(packages = "com.github.sparkzxl", importOptions = ImportOption.DoNotIncludeTests.class)
public class NoFastjsonDependencyArchitectureTest {

    @ArchTest
    static final ArchRule productionCodeMustNotDependOnFastjson =
            FreezingArchRule.freeze(
                    noClasses().that().resideInAPackage("com.github.sparkzxl..")
                            .should().dependOnClassesThat()
                            .resideInAPackage("com.alibaba.fastjson..")
                            .because("fastjson 仅允许经 JustAuth 传递依赖存在（057 依赖隔离）；"
                                    + "第一方代码一律使用 Jackson，防止 1.x 停更引擎回流"));
}
