package com.burncheck.common.arch;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import java.util.List;

/**
 * The clean-architecture rules from CLAUDE.md "Architecture and folder structure". Every service
 * runs them from its own ArchitectureTest through {@link #checkService(String)}.
 *
 * <p>Rules allow empty matches because a layer may hold no classes yet. LayerRulesTest proves each
 * rule still fails on code that breaks it.
 */
public final class LayerRules {

  public static final String ROOT = "com.burncheck";
  public static final String COMMON = ROOT + ".common";

  /** services/store: shared persistence adapters (table definitions, repositories). */
  public static final String STORE = ROOT + ".store";

  public static final List<String> SERVICES = List.of("api", "scanner", "ai", "notifier");

  /** Frameworks the domain layer and services/common must stay free of. */
  private static final String[] FRAMEWORKS = {
    "org.springframework..", "software.amazon..", "com.amazonaws..", "jakarta.persistence.."
  };

  private LayerRules() {}

  /** Domain depends on nothing outside itself: no outer layer and no framework. */
  public static ArchRule domainIsPure(String base) {
    return noClasses()
        .that()
        .resideInAPackage(base + ".domain..")
        .should()
        .dependOnClassesThat()
        .resideInAnyPackage(
            concat(FRAMEWORKS, base + ".application..", base + ".adapters..", base + ".entry.."))
        .as("domain must not depend on application, adapters, entry or a framework")
        .allowEmptyShould(true);
  }

  /** Application sees domain and its own ports only. */
  public static ArchRule applicationDoesNotDependOnOuterLayers(String base) {
    return noClasses()
        .that()
        .resideInAPackage(base + ".application..")
        .should()
        .dependOnClassesThat()
        .resideInAnyPackage(base + ".adapters..", base + ".entry..")
        .as("application must not depend on adapters or entry")
        .allowEmptyShould(true);
  }

  /** Entry wires adapters, never the other way round. */
  public static ArchRule adaptersDoNotDependOnEntry(String base) {
    return noClasses()
        .that()
        .resideInAPackage(base + ".adapters..")
        .should()
        .dependOnClassesThat()
        .resideInAPackage(base + ".entry..")
        .as("adapters must not depend on entry")
        .allowEmptyShould(true);
  }

  /**
   * A service shares code only through services/common, so it must not touch any package of another
   * service. This is stricter than "no importing each other's adapters" and covers it.
   */
  public static ArchRule doesNotDependOnOtherServices(String base, List<String> otherBases) {
    String[] others = otherBases.stream().map(other -> other + "..").toArray(String[]::new);
    return noClasses()
        .that()
        .resideInAPackage(base + "..")
        .should()
        .dependOnClassesThat()
        .resideInAnyPackage(others)
        .as("a service must not depend on another service's packages")
        .allowEmptyShould(true);
  }

  /**
   * services/store holds persistence adapters, so only a service's adapters and entry packages may
   * use it. Domain and application see ports only.
   */
  public static ArchRule storeOnlyInAdaptersAndEntry(String base, String storePackage) {
    return noClasses()
        .that()
        .resideInAnyPackage(base + ".domain..", base + ".application..")
        .should()
        .dependOnClassesThat()
        .resideInAPackage(storePackage + "..")
        .as("only adapters and entry may use services/store")
        .allowEmptyShould(true);
  }

  /** services/store is shared by the services, so it depends on none of them. */
  public static ArchRule storeIsIndependent() {
    String[] services = SERVICES.stream().map(s -> ROOT + "." + s + "..").toArray(String[]::new);
    return noClasses()
        .that()
        .resideInAPackage(STORE + "..")
        .should()
        .dependOnClassesThat()
        .resideInAnyPackage(services)
        .as("services/store must not depend on a service")
        .allowEmptyShould(true);
  }

  /** services/common is shared by everyone, so it depends on no service and no framework. */
  public static ArchRule commonIsIndependent() {
    String[] services = SERVICES.stream().map(s -> ROOT + "." + s + "..").toArray(String[]::new);
    return noClasses()
        .that()
        .resideInAPackage(COMMON + "..")
        .and()
        .resideOutsideOfPackage(COMMON + ".arch..")
        .should()
        .dependOnClassesThat()
        .resideInAnyPackage(concat(FRAMEWORKS, services))
        .as("services/common must not depend on a service, Spring or the AWS SDK")
        .allowEmptyShould(true);
  }

  /** Runs every layer rule against the production classes of one service, e.g. "scanner". */
  public static void checkService(String service) {
    String base = ROOT + "." + service;
    List<String> others =
        SERVICES.stream().filter(s -> !s.equals(service)).map(s -> ROOT + "." + s).toList();
    JavaClasses classes = importProduction(base);
    domainIsPure(base).check(classes);
    applicationDoesNotDependOnOuterLayers(base).check(classes);
    adaptersDoNotDependOnEntry(base).check(classes);
    doesNotDependOnOtherServices(base, others).check(classes);
    storeOnlyInAdaptersAndEntry(base, STORE).check(classes);
  }

  public static JavaClasses importProduction(String base) {
    return new ClassFileImporter()
        .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
        .importPackages(base);
  }

  private static String[] concat(String[] first, String... second) {
    String[] all = new String[first.length + second.length];
    System.arraycopy(first, 0, all, 0, first.length);
    System.arraycopy(second, 0, all, first.length, second.length);
    return all;
  }
}
