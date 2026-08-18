package com.splitwise.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * L'architettura esagonale verificata dalla build.
 * <p>
 * Il multi-modulo Maven impedisce gia' le dipendenze sbagliate a livello di compilazione; questi
 * test coprono cio' che il compilatore non vede: l'uso di librerie infrastrutturali dentro il
 * dominio e le scorciatoie fra adapter. Se un giorno qualcuno annotera' un'entita' di dominio con
 * {@code @Entity} "solo per fare in fretta", qui la build si ferma.
 */
@DisplayName("Vincoli architetturali")
class HexagonalArchitectureTest {

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.splitwise");

    @Test
    void il_dominio_non_conosce_alcun_framework() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("com.splitwise.domain..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "org.springframework..",
                        "jakarta.persistence..",
                        "jakarta.validation..",
                        "com.fasterxml.jackson..",
                        "io.swagger..",
                        "org.hibernate..")
                .because("il dominio deve poter essere compilato e testato senza infrastruttura");

        rule.check(CLASSES);
    }

    @Test
    void l_application_layer_non_dipende_da_spring() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("com.splitwise.application..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "org.springframework..",
                        "jakarta.persistence..",
                        "com.fasterxml.jackson..")
                .because("i casi d'uso devono restare istanziabili con new, senza contesto applicativo");

        rule.check(CLASSES);
    }

    @Test
    void il_dominio_non_dipende_dall_application_layer() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("com.splitwise.domain..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "com.splitwise.application..",
                        "com.splitwise.adapter..",
                        "com.splitwise.config..")
                .because("le dipendenze puntano verso l'interno, mai verso l'esterno");

        rule.check(CLASSES);
    }

    @Test
    void gli_adapter_non_si_chiamano_fra_loro() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("com.splitwise.adapter.rest..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "com.splitwise.adapter.persistence..",
                        "com.splitwise.adapter.security..",
                        "com.splitwise.adapter.notification..")
                .because("gli adapter comunicano solo attraverso le porte dell'application layer");

        rule.check(CLASSES);
    }

    @Test
    void solo_gli_adapter_e_il_bootstrap_conoscono_i_dettagli_tecnologici() {
        ArchRule rule = layeredArchitecture().consideringOnlyDependenciesInLayers()
                .layer("Domain").definedBy("com.splitwise.domain..")
                .layer("Application").definedBy("com.splitwise.application..")
                .layer("Adapters").definedBy("com.splitwise.adapter..")
                .layer("Bootstrap").definedBy("com.splitwise.config..", "com.splitwise")

                .whereLayer("Bootstrap").mayNotBeAccessedByAnyLayer()
                .whereLayer("Adapters").mayOnlyBeAccessedByLayers("Bootstrap")
                .whereLayer("Application").mayOnlyBeAccessedByLayers("Adapters", "Bootstrap")
                .whereLayer("Domain").mayOnlyBeAccessedByLayers("Application", "Adapters", "Bootstrap");

        rule.check(CLASSES);
    }

    @Test
    void i_controller_non_toccano_direttamente_i_repository() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("com.splitwise.adapter.rest..")
                .should().dependOnClassesThat().haveSimpleNameEndingWith("JpaRepository")
                .because("l'unico ingresso al sistema sono i casi d'uso");

        rule.check(CLASSES);
    }
}
