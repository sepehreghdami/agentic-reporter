package com.agenticreporter.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.library.GeneralCodingRules;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/** The rules of DESIGN.md, section 5.1, as tests. */
@AnalyzeClasses(packages = "com.agenticreporter", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule dependencies_come_through_the_constructor = GeneralCodingRules.NO_CLASSES_SHOULD_USE_FIELD_INJECTION;

    @ArchTest
    static final ArchRule the_core_knows_no_restaurants = noClasses().that().resideOutsideOfPackage("..pack..")
            .should().dependOnClassesThat().resideInAPackage("..pack..");

    @ArchTest
    static final ArchRule reports_and_data_know_no_model = noClasses().that().resideInAnyPackage("..identity..", "..calendar..", "..data..", "..reports..", "..pack.restaurant.report..")
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework.ai..", "..agent..");

    @ArchTest
    static final ArchRule only_the_lock_reads_business_data = classes().that().haveSimpleName("LockedDatabase")
            .should().onlyBeAccessed().byAnyPackage("..data..", "..reports..", "..sql..");

    @ArchTest
    static final ArchRule packages_have_no_cycles = slices().matching("com.agenticreporter.(*)..").should().beFreeOfCycles();
}
