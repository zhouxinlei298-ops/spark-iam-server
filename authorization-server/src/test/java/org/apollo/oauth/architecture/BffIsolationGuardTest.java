package org.apollo.oauth.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * BffIsolation防护测试。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@AnalyzeClasses(packages = "org.apollo.oauth", importOptions = ImportOption.DoNotIncludeTests.class)
class BffIsolationGuardTest {

    @ArchTest
    static final ArchRule bffBoundaryIsFreeOfSsoAndAuthorizationServerInternals = noClasses()
            .that().resideInAnyPackage("org.apollo.oauth.bff..")
            .or().haveFullyQualifiedName("org.apollo.oauth.bff.interfaces.controller.BffController")
            .should().dependOnClassesThat()
            .resideInAnyPackage(
                    "com.github.sparkzxl.iam.sso..",
                    "com.github.sparkzxl.iam.spring.web.sso..",
                    "com.github.sparkzxl.iam.server..",
                    "com.github.sparkzxl.iam.authentication..",
                    "org.apollo.oauth.iam..",
                    "org.apollo.oauth.administration..",
                    "org.apollo.oauth.bootstrap..");

    @ArchTest
    static final ArchRule authorizationServerAndAdministrationMustNotConsumeBffTypes = noClasses()
            .that().resideInAnyPackage(
                    "org.apollo.oauth.iam..",
                    "org.apollo.oauth.administration..",
                    "org.apollo.oauth.bootstrap..")
            .should().dependOnClassesThat()
            .resideInAnyPackage("org.apollo.oauth.bff..")
            .because("shared contracts belong to shared-kernel; importing BFF types from the host "
                    + "would keep the BFF module entangled after it is extracted into its own process");
}
