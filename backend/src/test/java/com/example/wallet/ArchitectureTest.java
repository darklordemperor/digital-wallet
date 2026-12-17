package com.example.wallet;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ArchitectureTest {

    private static JavaClasses importedClasses;

    @BeforeAll
    static void setUp() {
        importedClasses = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.example.wallet");
    }

    @Test
    void domainShouldNotDependOnSpringApplicationOrAdapter() {
        noClasses()
                .that()
                .resideInAPackage("..domain..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage("org.springframework..", "..application..", "..adapter..", "..config..")
                .allowEmptyShould(true)
                .check(importedClasses);
    }

    @Test
    void applicationShouldNotDependOnAdapterOrConfig() {
        noClasses()
                .that()
                .resideInAPackage("..application..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage("..adapter..", "..config..")
                .allowEmptyShould(true)
                .check(importedClasses);
    }

    @Test
    void domainExceptionsShouldExtendRuntimeException() {
        classes()
                .that()
                .resideInAPackage("..domain.exception..")
                .and()
                .areNotInterfaces()
                .should()
                .beAssignableTo(RuntimeException.class)
                .allowEmptyShould(true)
                .check(importedClasses);
    }
}
