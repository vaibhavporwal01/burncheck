package com.burncheck.common.checks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.burncheck.common.security.RoleTemplate;
import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

class CheckRegistryTest {

  /**
   * A check can never need a permission the student role lacks (CLAUDE.md security rule 1). A new
   * permission means changing SPEC, the template and its allowlist test together: stop and ask.
   */
  @Test
  void everyActionBurnCheckUsesIsInTheStudentRoleTemplate() throws IOException {
    Set<String> template = new HashSet<>(RoleTemplate.actions());
    Set<String> missing = new TreeSet<>(CheckRegistry.allActions());
    missing.removeAll(template);
    assertEquals(Set.of(), missing, "actions used but not granted by the template");
  }

  @Test
  void idsAndNamesAreUnique() {
    Set<String> ids = new HashSet<>();
    Set<String> names = new HashSet<>();
    for (CheckDefinition check : CheckRegistry.ALL) {
      assertTrue(ids.add(check.id()), check.id());
      assertTrue(names.add(check.name()), check.name());
    }
  }

  @Test
  void lookupById() {
    assertEquals(CheckRegistry.ROOT_MFA, CheckRegistry.byId("root-mfa").orElseThrow());
    assertTrue(CheckRegistry.byId("nope").isEmpty());
  }

  @Test
  void activeIsEveryActiveCheckInRegistryOrder() {
    List<CheckDefinition> active =
        CheckRegistry.ALL.stream().filter(CheckDefinition::active).toList();
    assertEquals(active, CheckRegistry.ACTIVE);
    CheckRegistry.ACTIVE.forEach(c -> assertEquals(CheckStatus.ACTIVE, c.status(), c.id()));
  }

  @Test
  void neverUsedRegionsIsPlannedUntilScanHistoryExists() {
    assertEquals(CheckStatus.PLANNED, CheckRegistry.NEW_REGION_RESOURCES.status());
    assertFalse(CheckRegistry.ACTIVE.contains(CheckRegistry.NEW_REGION_RESOURCES));
    assertTrue(CheckRegistry.allActions().contains("tag:GetResources"));
  }

  @Test
  void everyUsualSeverityIsOneOfTheCheckSeverities() {
    CheckRegistry.ALL.forEach(c -> assertTrue(c.severities().contains(c.severity()), c.id()));
  }
}
