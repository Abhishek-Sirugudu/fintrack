package com.fintrack.workerservice;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

@AnalyzeClasses(
        packages = "com.fintrack.workerservice",
        importOptions = ImportOption.DoNotIncludeTests.class
)
class ArchitectureBoundaryTest {

    @ArchTest
    static final ArchRule workerServiceShouldNotDependOnSpringWeb =
            noClasses()
                    .should().dependOnClassesThat().resideInAPackage("org.springframework.web..");

    @ArchTest
    static final ArchRule workerServiceShouldNotDependOnApiService =
            noClasses()
                    .should().dependOnClassesThat().resideInAPackage("com.fintrack.apiservice..");
}
