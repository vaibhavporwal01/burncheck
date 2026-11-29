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

/** The account has no AWS Budget. Raised only when budgets were actually read. */
public final class BudgetMissingCheck implements Check {

  @Override
  public CheckDefinition definition() {
    return CheckRegistry.BUDGET_MISSING;
  }

  @Override
  public List<Finding> evaluate(Inventory inventory) {
    if (!inventory.wasCollected(Kinds.BUDGETS) || !inventory.all(Kinds.BUDGETS).isEmpty()) {
      return List.of();
    }
    return List.of(
        Findings.of(
            definition(),
            "account:" + inventory.accountId() + "|budgets",
            CoverageGap.GLOBAL,
            UntrustedText.of("AWS Budgets"),
            Map.of("budgets", "0")));
  }
}
