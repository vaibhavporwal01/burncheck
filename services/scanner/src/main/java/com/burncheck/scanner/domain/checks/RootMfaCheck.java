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
import java.util.Optional;

/** The root user has no MFA device (iam:GetAccountSummary AccountMFAEnabled = 0). */
public final class RootMfaCheck implements Check {

  @Override
  public CheckDefinition definition() {
    return CheckRegistry.ROOT_MFA;
  }

  @Override
  public List<Finding> evaluate(Inventory inventory) {
    return inventory.all(Kinds.ACCOUNT_SUMMARY).stream()
        .filter(summary -> !summary.rootMfaEnabled())
        .map(summary ->
            new Finding(
                definition().id(),
                definition().severity(),
                "arn:aws:iam::" + inventory.accountId() + ":root",
                CoverageGap.GLOBAL,
                UntrustedText.of("Root user"),
                Map.of("accountMfaEnabled", "false"),
                Optional.empty()))
        .toList();
  }
}
