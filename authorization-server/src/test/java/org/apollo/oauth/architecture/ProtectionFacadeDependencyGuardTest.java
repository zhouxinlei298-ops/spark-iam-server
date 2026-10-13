package org.apollo.oauth.architecture;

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
            .importPackages("org.apollo.oauth");

    @Test
    void businessCodeMustNotDependOnSdkProtectionTransactionOperations() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("org.apollo.oauth..")
                .and().resideOutsideOfPackage("org.apollo.oauth.protection..")
                .should().dependOnClassesThat()
                .haveFullyQualifiedName("org.apollo.protection.sdk.write.ProtectionTransactionOperations");

        rule.check(PRODUCTION_CLASSES);
    }

    @Test
    void businessCodeMustNotReferenceRemovedHistoricalMigrationTypes() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("org.apollo.oauth..")
                .should().dependOnClassesThat()
                .haveNameMatching(".*HistoricalProtectedField.*");

        rule.check(PRODUCTION_CLASSES);
    }
}
