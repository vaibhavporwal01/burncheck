package com.burncheck.common.checks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.burncheck.common.domain.Severity;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CheckDefinitionTest {

  private static final FixSteps FIX = new FixSteps(List.of("Do the thing."), List.of());
  private static final String DOC = "https://docs.aws.amazon.com/x";

  @Test
  void shortFormIsActiveWithOneSeverity() {
    CheckDefinition c =
        new CheckDefinition(
            "a-check",
            "A",
            CheckCategory.SECURITY,
            Severity.LOW,
            Set.of("iam:ListUsers"),
            FIX,
            DOC);
    assertEquals(Set.of(Severity.LOW), c.severities());
    assertEquals(CheckStatus.ACTIVE, c.status());
    assertTrue(c.active());
  }

  @Test
  void usualSeverityMustBeAllowed() {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new CheckDefinition(
                "a-check",
                "A",
                CheckCategory.SECURITY,
                Severity.CRITICAL,
                Set.of(Severity.HIGH),
                CheckStatus.ACTIVE,
                Set.of("iam:ListUsers"),
                FIX,
                DOC));
  }

  @Test
  void coverageNoteIdsAreKebabCaseAndTextIsRequired() {
    assertThrows(IllegalArgumentException.class, () -> new CoverageNote("Bad Id", "a", "t"));
    assertThrows(IllegalArgumentException.class, () -> new CoverageNote("ok-id", "a", " "));
  }
}
