package com.burncheck.scanner.domain.checks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.burncheck.common.checks.CheckRegistry;
import com.burncheck.common.domain.Severity;
import com.burncheck.common.security.UntrustedText;
import java.util.Map;
import org.junit.jupiter.api.Test;

class FindingsTest {

  @Test
  void usesTheUsualSeverityByDefault() {
    assertEquals(
        Severity.HIGH,
        Findings.of(CheckRegistry.ROOT_MFA, "k", "global", UntrustedText.of("x"), Map.of())
            .severity());
  }

  @Test
  void refusesASeverityTheCheckDoesNotAllow() {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            Findings.of(
                CheckRegistry.ROOT_MFA,
                Severity.LOW,
                "k",
                "global",
                UntrustedText.of("x"),
                Map.of()));
  }
}
