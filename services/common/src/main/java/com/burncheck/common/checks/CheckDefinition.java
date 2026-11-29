package com.burncheck.common.checks;

import com.burncheck.common.domain.Severity;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * One entry in the versioned check registry (SPEC "Engine behaviour").
 *
 * @param id stable kebab-case id; part of every finding id, so never rename one
 * @param name short human name
 * @param severity the usual severity of a finding from this check
 * @param severities every severity a finding from this check may have; contains {@code severity}.
 *     Most checks have one; a check that escalates or softens on evidence lists each (e.g.
 *     root-mfa: HIGH, or CRITICAL when root access keys exist)
 * @param status {@link CheckStatus#PLANNED} checks are registered but not run yet
 * @param requiredActions the student-role actions the check needs; each must be in
 *     templates/burncheck-readonly.yaml (CheckRegistryTest), planned checks included
 */
public record CheckDefinition(
    String id,
    String name,
    CheckCategory category,
    Severity severity,
    Set<Severity> severities,
    CheckStatus status,
    Set<String> requiredActions,
    FixSteps fix,
    String docUrl) {

  private static final Pattern ID = Pattern.compile("^[a-z0-9]+(-[a-z0-9]+)*$");

  public CheckDefinition {
    Objects.requireNonNull(id);
    Objects.requireNonNull(name);
    Objects.requireNonNull(category);
    Objects.requireNonNull(severity);
    Objects.requireNonNull(status);
    Objects.requireNonNull(fix);
    Objects.requireNonNull(docUrl);
    severities = Set.copyOf(severities);
    requiredActions = Set.copyOf(requiredActions);
    if (!ID.matcher(id).matches()) {
      throw new IllegalArgumentException("check id must be kebab-case: " + id);
    }
    if (!severities.contains(severity)) {
      throw new IllegalArgumentException(id + ": the usual severity must be one of its severities");
    }
    if (requiredActions.isEmpty()) {
      throw new IllegalArgumentException(id + ": a check needs at least one action");
    }
    if (!docUrl.startsWith("https://docs.aws.amazon.com/")) {
      throw new IllegalArgumentException(id + ": doc links point at AWS documentation");
    }
  }

  /** An active check whose findings always have {@code severity}. */
  public CheckDefinition(
      String id,
      String name,
      CheckCategory category,
      Severity severity,
      Set<String> requiredActions,
      FixSteps fix,
      String docUrl) {
    this(
        id,
        name,
        category,
        severity,
        Set.of(severity),
        CheckStatus.ACTIVE,
        requiredActions,
        fix,
        docUrl);
  }

  public boolean active() {
    return status == CheckStatus.ACTIVE;
  }
}
