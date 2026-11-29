package com.burncheck.scanner.domain.checks;

import com.burncheck.common.checks.CheckDefinition;
import com.burncheck.common.domain.Severity;
import com.burncheck.common.money.CentsRange;
import com.burncheck.common.security.UntrustedText;
import com.burncheck.scanner.domain.Finding;
import java.util.Map;
import java.util.Optional;

/**
 * Builds findings for a check, so no check can report a severity its registry entry does not allow.
 */
final class Findings {

  private Findings() {}

  /** A finding at the check's usual severity. */
  static Finding of(
      CheckDefinition check,
      String resourceKey,
      String region,
      UntrustedText displayName,
      Map<String, String> evidence) {
    return of(check, check.severity(), resourceKey, region, displayName, evidence);
  }

  /**
   * @throws IllegalArgumentException if {@code severity} is not one of the check's severities (a
   *     bug in the check, caught by its unit tests)
   */
  static Finding of(
      CheckDefinition check,
      Severity severity,
      String resourceKey,
      String region,
      UntrustedText displayName,
      Map<String, String> evidence) {
    if (!check.severities().contains(severity)) {
      throw new IllegalArgumentException(
          check.id() + " may not report " + severity + ", only " + check.severities());
    }
    return new Finding(
        check.id(),
        severity,
        resourceKey,
        region,
        displayName,
        evidence,
        Optional.<CentsRange>empty());
  }
}
