package com.burncheck.scanner.domain.checks;

import com.burncheck.common.checks.CheckDefinition;
import com.burncheck.common.checks.CheckRegistry;
import com.burncheck.common.security.UntrustedText;
import com.burncheck.scanner.domain.CoverageGap;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.inventory.Inventory;
import com.burncheck.scanner.domain.inventory.Kinds;
import java.util.List;
import java.util.Map;

/** The root user has access keys (iam:GetAccountSummary AccountAccessKeysPresent = 1). */
public final class RootAccessKeysCheck implements Check {

  @Override
  public CheckDefinition definition() {
    return CheckRegistry.ROOT_ACCESS_KEYS;
  }

  @Override
  public List<Finding> evaluate(Inventory inventory) {
    return inventory.all(Kinds.ACCOUNT_SUMMARY).stream()
        .filter(summary -> summary.rootAccessKeysPresent())
        .map(summary ->
            Findings.of(
                definition(),
                "arn:aws:iam::" + inventory.accountId() + ":root|access-keys",
                CoverageGap.GLOBAL,
                UntrustedText.of("Root user"),
                Map.of("accountAccessKeysPresent", "true")))
        .toList();
  }
}
