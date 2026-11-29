package com.burncheck.scanner.domain.checks;

import com.burncheck.common.checks.CheckDefinition;
import com.burncheck.common.checks.CheckRegistry;
import com.burncheck.common.domain.Severity;
import com.burncheck.common.security.UntrustedText;
import com.burncheck.scanner.domain.CoverageGap;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.inventory.Inventory;
import com.burncheck.scanner.domain.inventory.Kinds;
import java.util.List;
import java.util.Map;

/**
 * AWS reports no MFA on the root user (iam:GetAccountSummary AccountMFAEnabled = 0). HIGH, because
 * an Organizations member account may have a root user with no password at all, which this summary
 * cannot show (DECISIONS #51). CRITICAL when root access keys exist: then root credentials provably
 * exist and can be used without MFA.
 */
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
            Findings.of(
                definition(),
                summary.rootAccessKeysPresent() ? Severity.CRITICAL : Severity.HIGH,
                "arn:aws:iam::" + inventory.accountId() + ":root",
                CoverageGap.GLOBAL,
                UntrustedText.of("Root user"),
                Map.of(
                    "accountMfaEnabled",
                    "false",
                    "rootAccessKeysPresent",
                    Boolean.toString(summary.rootAccessKeysPresent()))))
        .toList();
  }
}
