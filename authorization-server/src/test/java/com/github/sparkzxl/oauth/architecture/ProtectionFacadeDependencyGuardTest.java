package com.github.sparkzxl.oauth.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * 保护门面依赖守卫。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
class ProtectionFacadeDependencyGuardTest {

    private static final JavaClasses PRODUCTION_CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.github.sparkzxl.oauth");

    @Test
    void businessCodeMustNotDependOnSdkProtectionTransactionOperations() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("com.github.sparkzxl.oauth..")
                .and().resideOutsideOfPackage("com.github.sparkzxl.oauth.protection..")
                .should().dependOnClassesThat()
                .haveFullyQualifiedName("com.github.sparkzxl.protection.sdk.write.ProtectionTransactionOperations");

        rule.check(PRODUCTION_CLASSES);
    }

    @Test
    void businessCodeMustNotReferenceRemovedHistoricalMigrationTypes() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("com.github.sparkzxl.oauth..")
                .should().dependOnClassesThat()
                .haveNameMatching(".*HistoricalProtectedField.*");

        rule.check(PRODUCTION_CLASSES);
    }

    @Test
    void businessCodeMustNotDependOnProtectionClientInternals() {
        noClasses().that().resideInAPackage("com.github.sparkzxl.oauth..")
                .and().resideOutsideOfPackage("com.github.sparkzxl.oauth.protection..")
                .should().dependOnClassesThat()
                .haveFullyQualifiedName("com.github.sparkzxl.protection.sdk.DataProtectionClient")
                .orShould().dependOnClassesThat()
                .haveFullyQualifiedName("com.github.sparkzxl.protection.embedded.client.EmbeddedDataProtectionClient")
                .check(PRODUCTION_CLASSES);
    }

    @Test
    void businessCodeMustNotDependOnProtectionProjectionInternals() {
        noClasses().that().resideInAPackage("com.github.sparkzxl.oauth..")
                .and().resideOutsideOfPackage("com.github.sparkzxl.oauth.protection..")
                .should().dependOnClassesThat()
                .haveFullyQualifiedName(
                        "com.github.sparkzxl.oauth.protection.domain.repository.ProtectedFieldValueRepository")
                .orShould().dependOnClassesThat()
                .haveFullyQualifiedName(
                        "com.github.sparkzxl.oauth.protection.infrastructure.entity.ProtectedFieldValue")
                .orShould().dependOnClassesThat()
                .haveFullyQualifiedName("com.github.sparkzxl.protection.sdk.projection.ProtectedFieldValueStore")
                .orShould().dependOnClassesThat()
                .haveFullyQualifiedName("com.github.sparkzxl.protection.sdk.operation.ProtectionSearchTokenPreparer")
                .check(PRODUCTION_CLASSES);
    }

    @Test
    void protectionAdapterMustNotDependOnBusinessPackages() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("com.github.sparkzxl.oauth.protection..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "com.github.sparkzxl.oauth.administration..",
                        "com.github.sparkzxl.oauth.authentication..",
                        "com.github.sparkzxl.oauth.authorization..",
                        "com.github.sparkzxl.oauth.bootstrap..");

        rule.check(PRODUCTION_CLASSES);
    }

    @Test
    void businessApplicationCodeMustNotDependOnProtectionInternalPackages() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("com.github.sparkzxl.oauth..application..")
                .and().resideOutsideOfPackage("com.github.sparkzxl.oauth.protection..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "com.github.sparkzxl.oauth.protection.domain..",
                        "com.github.sparkzxl.oauth.protection.infrastructure..",
                        "com.github.sparkzxl.oauth.protection.application.service..");

        rule.check(PRODUCTION_CLASSES);
    }
}
