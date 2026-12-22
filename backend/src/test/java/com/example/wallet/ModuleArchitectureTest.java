package com.example.wallet;

import static com.tngtech.archunit.base.DescribedPredicate.alwaysTrue;
import static com.tngtech.archunit.base.DescribedPredicate.describe;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.wallet.adapter.in.web.RecipientInput;
import com.example.wallet.application.port.out.LedgerEntryRepository;
import com.example.wallet.application.port.out.UserRepository;
import com.example.wallet.application.port.out.WalletRepository;
import com.example.wallet.application.usecase.ChangeWalletStatusUseCase;
import com.example.wallet.application.usecase.GetTransactionHistoryUseCase;
import com.example.wallet.application.usecase.RecipientDirectory;
import com.example.wallet.application.usecase.ResolvedRecipient;
import com.example.wallet.application.usecase.StepUpPolicy;
import com.example.wallet.application.usecase.TransferUseCase;
import com.example.wallet.domain.exception.SelfTransferNotAllowedException;
import com.example.wallet.domain.model.RecipientRef;
import com.example.wallet.domain.model.TransactionItem;
import com.example.wallet.domain.model.User;
import com.example.wallet.domain.model.Wallet;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Boundaries of the modular monolith. Classes not moved into a module yet live in the legacy packages. */
class ModuleArchitectureTest {

    private static final String ROOT = "com.example.wallet.";

    /** Each module and the modules it may use. Add a module here when its classes move. */
    private static final Map<String, List<String>> ALLOWED_DEPENDENCIES = Map.of(
            "shared", List.of(),
            "audit", List.of("shared"),
            "notification", List.of("shared", "audit"),
            "risk", List.of("shared", "audit"),
            "scheduling", List.of("shared", "audit"),
            "reporting", List.of("shared", "audit", "notification"));

    private static final String[] LEGACY_PACKAGES = {
        ROOT + "domain..", ROOT + "application..", ROOT + "adapter..", ROOT + "config.."
    };

    /** Legacy classes a module may still use, until the identity, recipient, ledger and transfer modules exist. */
    private static final Map<String, Set<Class<?>>> TEMPORARY_LEGACY_DEPENDENCIES = Map.of(
            "notification",
            Set.of(User.class, UserRepository.class),
            "risk",
            Set.of(WalletRepository.class, ChangeWalletStatusUseCase.class),
            "scheduling",
            Set.of(
                    User.class,
                    StepUpPolicy.class,
                    RecipientDirectory.class,
                    ResolvedRecipient.class,
                    RecipientInput.class,
                    RecipientRef.class,
                    RecipientRef.Type.class,
                    SelfTransferNotAllowedException.class,
                    TransferUseCase.class),
            "reporting",
            Set.of(
                    User.class,
                    UserRepository.class,
                    Wallet.class,
                    WalletRepository.class,
                    TransactionItem.class,
                    LedgerEntryRepository.class,
                    GetTransactionHistoryUseCase.class));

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
    void moduleShouldNotDependOnLegacyPackages(String module) {
        Set<Class<?>> exceptions = TEMPORARY_LEGACY_DEPENDENCIES.getOrDefault(module, Set.of());

        noClasses()
                .that()
                .resideInAPackage(ROOT + module + "..")
                .should()
                .dependOnClassesThat(describe(
                        "are legacy classes without a temporary exception",
                        c -> resideInAnyPackage(LEGACY_PACKAGES).test(c)
                                && exceptions.stream().noneMatch(c::isEquivalentTo)))
                .check(importedClasses);
    }

    @Test
    void modulesShouldBeFreeOfCycles() {
        slices().matching(ROOT + "(*)..")
                .should()
                .beFreeOfCycles()
                // The legacy packages still depend on each other and on the modules until they are emptied.
                .ignoreDependency(resideInAnyPackage(LEGACY_PACKAGES), alwaysTrue())
                .ignoreDependency(alwaysTrue(), resideInAnyPackage(LEGACY_PACKAGES))
                .check(importedClasses);
    }

    /** A package outside the known set would escape every rule above. */
    @Test
    void everyClassShouldBelongToAKnownModuleOrLegacyPackage() {
        String[] known = Stream.concat(modules().map(module -> ROOT + module + ".."), Stream.of(LEGACY_PACKAGES))
                .toArray(String[]::new);

        assertThat(importedClasses.stream()
                        .filter(c -> !resideInAPackage("com.example.wallet").test(c))
                        .filter(c -> !resideInAnyPackage(known).test(c)))
                .isEmpty();
    }
}
