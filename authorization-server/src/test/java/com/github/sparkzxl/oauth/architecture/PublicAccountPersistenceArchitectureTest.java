package com.github.sparkzxl.oauth.architecture;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.github.sparkzxl.oauth.administration.principal.application.service.PublicPasswordResetCommitService;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.PublicAccountOperationMapper;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.PublicPasswordResetRevocationMapper;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.job.PublicPasswordResetRevocationDispatcher;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertFalse;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

/** 固定公开账号所在主体域的持久化框架边界，防止业务层绕过 Mapper。 */
class PublicAccountPersistenceArchitectureTest {
    @Test
    void principalApplicationAndRepositoriesDoNotUseDirectJdbc() {
        noClasses().that().resideInAnyPackage(
                "com.github.sparkzxl.oauth.administration.principal.application..",
                "com.github.sparkzxl.oauth.administration.principal.infrastructure.repository..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "org.springframework.jdbc.core..", "java.sql..", "javax.sql..")
                .check(new ClassFileImporter().withImportOption(new com.tngtech.archunit.core.importer.ImportOption.DoNotIncludeTests()).importPackages("com.github.sparkzxl.oauth.administration.principal"));
    }

    @Test
    void resetUseCaseDoesNotDependOnInfrastructureAndDispatcherIsAJob() {
        com.tngtech.archunit.core.domain.JavaClasses types = new ClassFileImporter().importClasses(
                PublicPasswordResetCommitService.class, PublicPasswordResetRevocationDispatcher.class);
        noClasses().that().haveSimpleName("PublicPasswordResetCommitService")
                .should().dependOnClassesThat().resideInAPackage("..infrastructure..")
                .check(types);
        classes().that().haveSimpleName("PublicPasswordResetCommitService")
                .should().resideInAPackage("..principal.application.service").check(types);
        classes().that().haveSimpleName("PublicPasswordResetRevocationDispatcher")
                .should().resideInAPackage("..principal.infrastructure.job").check(types);
    }

    @Test
    void compositeKeyMappersDoNotInheritSingleKeyCrud() {
        assertFalse(BaseMapper.class.isAssignableFrom(PublicAccountOperationMapper.class));
        assertFalse(BaseMapper.class.isAssignableFrom(PublicPasswordResetRevocationMapper.class));
    }
}
