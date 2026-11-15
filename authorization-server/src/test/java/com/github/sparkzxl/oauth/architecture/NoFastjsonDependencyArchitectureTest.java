package com.github.sparkzxl.oauth.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * fastjson 回流守卫（057）。
 *
 * <p>spark-iam-server 第一方代码（本仓全部包根 {@code com.github.sparkzxl.oauth..} /
 * {@code security..} / {@code generator..} / {@code integration..}）禁止依赖
 * com.alibaba.fastjson；JSON 一律走 Jackson（Spring MVC ObjectMapper / JsonUtils.getJson()）。</p>
 *
 * <p>057 终态裁决（2026-11-15）：基座层（sparkzxl-framework）保留存量 fastjson（下游引用面
 * 广 + 信创验证期不宜动基座），故本守卫主体收窄至本仓包根——sparkzxl-framework 的
 * {@code core/...} 与 spark-iam 框架的 {@code iam..} 等依赖 jar 包不在主体内，其 fastjson
 * 存量不参与判定；justauth API 边界（{@code iam.social.justauth}，SparkIAM 框架仓）亦不在
 * 主体内，无需单独豁免。057 M0 曾以 FreezingArchRule 冻结存量过渡，M1 完成后存量烧减为
 * 零，M4 起为绝对规则（冻结 store 已删除）。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-15
 */
@AnalyzeClasses(packages = "com.github.sparkzxl", importOptions = ImportOption.DoNotIncludeTests.class)
public class NoFastjsonDependencyArchitectureTest {

    @ArchTest
    static final ArchRule productionCodeMustNotDependOnFastjson =
            noClasses().that().resideInAPackage("com.github.sparkzxl.oauth..")
                    .or().resideInAPackage("com.github.sparkzxl.security..")
                    .or().resideInAPackage("com.github.sparkzxl.generator..")
                    .or().resideInAPackage("com.github.sparkzxl.integration..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.alibaba.fastjson..")
                    .because("fastjson 终态定位是 JustAuth 传递依赖 + 基座层存量（057 裁决）；"
                            + "spark-iam-server 第一方代码一律使用 Jackson，防止回流");
}
