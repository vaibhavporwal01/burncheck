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
 * @param requiredActions the student-role actions the check needs; each must be in
 *     templates/burncheck-readonly.yaml (CheckRegistryTest)
 */
public record CheckDefinition(
    String id,
    String name,
    CheckCategory category,
    Severity severity,
    Set<String> requiredActions,
    FixSteps fix,
    String docUrl) {

  private static final Pattern ID = Pattern.compile("^[a-z0-9]+(-[a-z0-9]+)*$");

  public CheckDefinition {
    Objects.requireNonNull(id);
    Objects.requireNonNull(name);
    Objects.requireNonNull(category);
    Objects.requireNonNull(severity);
    Objects.requireNonNull(fix);
    Objects.requireNonNull(docUrl);
    requiredActions = Set.copyOf(requiredActions);
    if (!ID.matcher(id).matches()) {
      throw new IllegalArgumentException("check id must be kebab-case: " + id);
    }
    if (requiredActions.isEmpty()) {
      throw new IllegalArgumentException(id + ": a check needs at least one action");
    }
    if (!docUrl.startsWith("https://docs.aws.amazon.com/")) {
      throw new IllegalArgumentException(id + ": doc links point at AWS documentation");
    }
  }
}
