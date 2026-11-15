package com.github.sparkzxl.oauth.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * InternalPackageIsolation测试。
 *
 * @author zhouxinlei
 * @since 2026-07-30
 */
@AnalyzeClasses(packages = "com.github.sparkzxl", importOptions = ImportOption.DoNotIncludeTests.class)
public class InternalPackageIsolationTest {

    @ArchTest
    static final ArchRule productionCodeMustNotReferenceSparkIamInternalPackages =
            noClasses().that().resideInAPackage("com.github.sparkzxl..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.github.sparkzxl.iam..internal..")
                    .because("SparkIAM internal packages (*.internal.*) are implementation details "
                            + "that must not be referenced by host applications; use public facades "
                            + "or protocol endpoints instead");
}
