package com.burncheck.common.arch;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Proves the layer rules catch real violations. The service layers start out almost empty, so
 * without this a rule could be wrong and still pass everywhere.
 */
class LayerRulesTest {

  private static final String FIXTURES = "com.burncheck.archfixture";
  private static final String ALPHA = FIXTURES + ".alpha";
  private static final String BETA = FIXTURES + ".beta";
  private static final String CLEAN = FIXTURES + ".clean";
  private static final String FRAMEWORKS = FIXTURES + ".frameworks";
  private static final String STORE = FIXTURES + ".store";

  private static final JavaClasses CLASSES = new ClassFileImporter().importPackages(FIXTURES);

  @Test
  void domainReachingIntoAdaptersFails() {
    assertViolation(LayerRules.domainIsPure(ALPHA), "BadDomain");
  }

  /** One bad domain class per banned framework; each must be reported by name. */
  @ParameterizedTest
  @ValueSource(strings = {"UsesSpring", "UsesAwsSdk", "UsesLambdaRuntime", "UsesJpa"})
  void domainUsingABannedFrameworkFails(String offendingClass) {
    assertViolation(LayerRules.domainIsPure(FRAMEWORKS), offendingClass);
  }

  @Test
  void domainUsingOnlyTheJdkIsNotReported() {
    AssertionError error =
        assertThrows(
            AssertionError.class, () -> LayerRules.domainIsPure(FRAMEWORKS).check(CLASSES));
    assertFalse(error.getMessage().contains("UsesNoFramework"), error::getMessage);
  }

  @Test
  void applicationReachingIntoAdaptersFails() {
    assertViolation(LayerRules.applicationDoesNotDependOnOuterLayers(ALPHA), "BadUseCase");
  }

  @Test
  void adapterReachingIntoEntryFails() {
    assertViolation(LayerRules.adaptersDoNotDependOnEntry(ALPHA), "BadAdapter");
  }

  @Test
  void importingAnotherServicesAdapterFails() {
    assertViolation(
        LayerRules.doesNotDependOnOtherServices(ALPHA, List.of(BETA)), "BadCrossService");
  }

  @Test
  void applicationUsingTheStoreFails() {
    assertViolation(LayerRules.storeOnlyInAdaptersAndEntry(ALPHA, STORE), "UseCaseUsingStore");
  }

  @Test
  void adapterUsingTheStoreIsNotReported() {
    AssertionError error =
        assertThrows(
            AssertionError.class,
            () -> LayerRules.storeOnlyInAdaptersAndEntry(ALPHA, STORE).check(CLASSES));
    assertFalse(error.getMessage().contains("StoreAdapter"), error::getMessage);
  }

  @Test
  void layerCorrectCodePasses() {
    assertDoesNotThrow(() -> LayerRules.domainIsPure(CLEAN).check(CLASSES));
    assertDoesNotThrow(
        () -> LayerRules.applicationDoesNotDependOnOuterLayers(CLEAN).check(CLASSES));
    assertDoesNotThrow(() -> LayerRules.adaptersDoNotDependOnEntry(CLEAN).check(CLASSES));
    assertDoesNotThrow(
        () -> LayerRules.doesNotDependOnOtherServices(CLEAN, List.of(ALPHA, BETA)).check(CLASSES));
    assertDoesNotThrow(() -> LayerRules.storeOnlyInAdaptersAndEntry(CLEAN, STORE).check(CLASSES));
  }

  private static void assertViolation(ArchRule rule, String offendingClass) {
    AssertionError error = assertThrows(AssertionError.class, () -> rule.check(CLASSES));
    assertTrue(
        error.getMessage().contains(offendingClass),
        () -> "expected a violation naming " + offendingClass + " but got: " + error.getMessage());
  }
}
