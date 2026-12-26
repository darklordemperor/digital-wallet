package com.example.wallet;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;
import static java.util.Map.entry;
import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Boundaries of the modular monolith: every class lives in a module or in {@code config}, which wires them. */
class ModuleArchitectureTest {

    private static final String ROOT = "com.example.wallet.";

    /** Each module and the modules it may use. Add new modules here. */
    private static final Map<String, List<String>> ALLOWED_DEPENDENCIES = Map.ofEntries(
            entry("shared", List.of()),
            entry("audit", List.of("shared")),
            entry("ledger", List.of("shared", "audit")),
            entry("identity", List.of("shared", "audit", "ledger", "notification")),
            entry("notification", List.of("shared")),
            entry("recipient", List.of("shared", "audit", "ledger", "identity")),
            entry("payment", List.of("shared", "audit", "ledger", "identity", "notification")),
            entry("transfer", List.of("shared", "audit", "ledger", "identity", "notification", "recipient")),
            entry(
                    "interbank",
                    List.of("shared", "audit", "ledger", "identity", "notification", "recipient", "transfer")),
            entry("risk", List.of("shared", "audit", "ledger", "identity", "transfer")),
            entry("scheduling", List.of("shared", "audit", "identity", "recipient", "transfer")),
            entry("reporting", List.of("shared", "audit", "ledger", "identity", "notification")),
            entry("admin", List.of("shared", "audit", "ledger", "payment", "transfer", "risk", "reporting")));

    /** The composition root: it may use every module, and no module may use it. */
    private static final String CONFIG = ROOT + "config..";

    private static JavaClasses importedClasses;

    @BeforeAll
    static void setUp() {
        importedClasses = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.example.wallet");
    }

    static Stream<String> modules() {
        return ALLOWED_DEPENDENCIES.keySet().stream().sorted();
    }

    @ParameterizedTest
    @MethodSource("modules")
    void moduleShouldOnlyDependOnAllowedModules(String module) {
        String[] forbidden = modules()
                .filter(other -> !other.equals(module))
                .filter(other -> !ALLOWED_DEPENDENCIES.get(module).contains(other))
                .map(other -> ROOT + other + "..")
                .toArray(String[]::new);

        noClasses()
                .that()
                .resideInAPackage(ROOT + module + "..")
                .should()
                .dependOnClassesThat(resideInAnyPackage(forbidden))
                .check(importedClasses);
    }

    @ParameterizedTest
    @MethodSource("modules")
    void moduleShouldNotDependOnConfig(String module) {
        noClasses()
                .that()
                .resideInAPackage(ROOT + module + "..")
                .should()
                .dependOnClassesThat(resideInAPackage(CONFIG))
                .check(importedClasses);
    }

    /** Every module but {@code shared}, which exists to be used directly. */
    static Stream<String> modulesBehindAnApi() {
        return modules().filter(module -> !module.equals("shared"));
    }

    @ParameterizedTest
    @MethodSource("modulesBehindAnApi")
    void moduleShouldOnlyBeUsedThroughItsApi(String module) {
        noClasses()
                .that()
                .resideOutsideOfPackages(ROOT + module + "..", CONFIG)
                .should()
                .dependOnClassesThat(
                        resideInAPackage(ROOT + module + "..").and(not(resideInAPackage(ROOT + module + ".api.."))))
                .check(importedClasses);
    }

    /** {@code config} wires filters, settings and error responses, but it must not run a module's logic directly. */
    @ParameterizedTest
    @MethodSource("modulesBehindAnApi")
    void configShouldNotUseTheApplicationLayerOf(String module) {
        noClasses()
                .that()
                .resideInAPackage(CONFIG)
                .should()
                .dependOnClassesThat(resideInAPackage(ROOT + module + ".application.."))
                .check(importedClasses);
    }

    /** An api that exposes an internal type would leak the module again. Validation annotations are fine. */
    @ParameterizedTest
    @MethodSource("modulesBehindAnApi")
    void apiShouldNotExposeInternalTypes(String module) {
        classes()
                .that()
                .resideInAPackage(ROOT + module + ".api..")
                .should()
                .onlyDependOnClassesThat()
                .resideInAnyPackage(ROOT + "*.api..", ROOT + "shared..", "java..", "jakarta.validation..")
                // admin and scheduling have no api: no other module uses them.
                .allowEmptyShould(true)
                .check(importedClasses);
    }

    @Test
    void modulesShouldBeFreeOfCycles() {
        slices().matching(ROOT + "(*)..").should().beFreeOfCycles().check(importedClasses);
    }

    /** A package outside the known set would escape every rule above. */
    @Test
    void everyClassShouldBelongToAKnownModuleOrConfig() {
        String[] known = Stream.concat(modules().map(module -> ROOT + module + ".."), Stream.of(CONFIG))
                .toArray(String[]::new);

        assertThat(importedClasses.stream()
                        .filter(c -> !resideInAPackage("com.example.wallet").test(c))
                        .filter(c -> !resideInAnyPackage(known).test(c)))
                .isEmpty();
    }
}
