package com.github.sparkzxl.oauth.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * fastjson 回流守卫（057）。
 *
 * <p>第一方代码（含 classpath 上的 sparkzxl 框架 jar）禁止依赖 com.alibaba.fastjson：
 * fastjson 终态定位是「仅供 JustAuth 1.16.7 的被隔离传递依赖 + BOM 钉版」，
 * JSON 一律走 Jackson（Spring MVC ObjectMapper / JsonUtils.getJson()）。</p>
 *
 * <p>057 M0 合入时经 FreezingArchRule 冻结存量过渡（M1→M4 烧减），M4 完成后已删除冻结
 * store，本规则自 057 M4 起为绝对规则。唯一永久豁免是 spark-iam justauth 集成层：
 * JustAuth 1.16.7 的 {@code AuthUser.getRawUserInfo()} 返回类型钉死为 fastjson JSONObject
 * （不可 exclude，见 057 §6.3），集成代码以 Map 接口接收该类型，依赖仅存在于 API 边界。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-15
 */
@AnalyzeClasses(packages = "com.github.sparkzxl", importOptions = ImportOption.DoNotIncludeTests.class)
public class NoFastjsonDependencyArchitectureTest {

    @ArchTest
    static final ArchRule productionCodeMustNotDependOnFastjson =
            noClasses().that().resideInAPackage("com.github.sparkzxl..")
                    .and().resideOutsideOfPackage("com.github.sparkzxl.iam.social.justauth..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.alibaba.fastjson..")
                    .because("fastjson 仅允许经 JustAuth 传递依赖存在（057 依赖隔离，§6.3 API 边界豁免）；"
                            + "第一方代码一律使用 Jackson，防止 1.x 停更引擎回流");
}
