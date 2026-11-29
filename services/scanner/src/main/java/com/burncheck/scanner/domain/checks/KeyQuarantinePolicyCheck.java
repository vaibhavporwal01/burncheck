package com.burncheck.scanner.domain.checks;

import com.burncheck.common.checks.CheckDefinition;
import com.burncheck.common.checks.CheckRegistry;
import com.burncheck.scanner.domain.CoverageGap;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.inventory.Inventory;
import com.burncheck.scanner.domain.inventory.Kinds;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * AWS attached one of its compromised-key quarantine policies to a user: it found one of the user's
 * access keys in public.
 */
public final class KeyQuarantinePolicyCheck implements Check {

  static final Set<String> QUARANTINE_POLICIES =
      Set.of(
          "AWSCompromisedKeyQuarantine",
          "AWSCompromisedKeyQuarantineV2",
          "AWSCompromisedKeyQuarantineV3");

  @Override
  public CheckDefinition definition() {
    return CheckRegistry.KEY_QUARANTINE_POLICY;
  }

  @Override
  public List<Finding> evaluate(Inventory inventory) {
    return inventory.all(Kinds.IAM_USERS).stream()
        .flatMap(user ->
            user.attachedPolicyNames().stream()
                .filter(QUARANTINE_POLICIES::contains)
                .map(policy ->
                    Findings.of(
                        definition(),
                        user.arn() + "|policy|" + policy,
                        CoverageGap.GLOBAL,
                        user.name(),
                        Map.of("policyName", policy))))
        .toList();
  }
}
