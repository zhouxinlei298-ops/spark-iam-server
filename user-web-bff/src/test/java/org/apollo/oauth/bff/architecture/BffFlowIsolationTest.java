package org.apollo.oauth.bff.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import org.apollo.oauth.bff.infrastructure.api.BffAdminApiClient;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * BFF流程Isolation测试。
 *
 * @author zhouxinlei
 * @since 2026-08-17
 */
@AnalyzeClasses(packages = "org.apollo.oauth.bff", importOptions = ImportOption.DoNotIncludeTests.class)
class BffFlowIsolationTest {

    @ArchTest
    static final ArchRule bffMustNotDependOnDynamicFlowInfrastructure = noClasses()
            .should().dependOnClassesThat()
            .resideInAnyPackage("com.github.sparkzxl.iam.flow..")
            .because("user-web-bff does not own FlowDefinition bindings, FlowTask execution, or local identity materialization");

    @ArchTest
    static final ArchRule bffMustNotUseOAuth2ClientFlow = noClasses()
            .should().dependOnClassesThat()
            .haveFullyQualifiedName("com.github.sparkzxl.iam.oauth2.client.flow.OAuth2ClientFlow")
            .because("OAuth2ClientFlow is only for a federation host that owns external identity materialization");

    @ArchTest
    static final ArchRule bffMustNotDependOnAuthorizationServerOrAdministrationInternals = noClasses()
            .that().resideInAnyPackage("org.apollo.oauth.bff..")
            .should().dependOnClassesThat()
            .resideInAnyPackage(
                    "com.github.sparkzxl.iam.server..",
                    "com.github.sparkzxl.iam.sso..",
                    "com.github.sparkzxl.iam.spring.web.sso..",
                    "com.github.sparkzxl.iam.authentication..",
                    "org.apollo.oauth.iam..",
                    "org.apollo.oauth.administration..")
            .because("user-web-bff cooperates through standard OIDC and Bearer HTTP contracts only");

    @ArchTest
    static final ArchRule bffMustNotDependOnTheApolloBootstrapAssembly = noClasses()
            .that().resideInAnyPackage("org.apollo.oauth.bff..")
            .should().dependOnClassesThat()
            .resideInAnyPackage("org.apollo.oauth.bootstrap..")
            .because("the Apollo bootstrap assembly owns host beans, filters and exception handling; "
                    + "the BFF must stay deployable outside the authorization-server process");

    @ArchTest
    static final ArchRule administrationAccessMustStayBehindTheBffHttpPort = classes()
            .that().implement(BffAdminApiClient.class)
            .should().resideInAPackage("org.apollo.oauth.bff.infrastructure.api..")
            .because("the only Administration access port is the outbound HTTP adapter; "
                    + "in-process administration access must not be added");
}
