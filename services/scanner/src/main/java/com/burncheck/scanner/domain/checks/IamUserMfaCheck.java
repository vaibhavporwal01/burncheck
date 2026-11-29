package com.burncheck.scanner.domain.checks;

import com.burncheck.common.checks.CheckDefinition;
import com.burncheck.common.checks.CheckRegistry;
import com.burncheck.scanner.domain.CoverageGap;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.inventory.Inventory;
import com.burncheck.scanner.domain.inventory.Kinds;
import java.util.List;
import java.util.Map;

/**
 * An IAM user has no MFA device. "Not confirmed": without iam:GetLoginProfile we cannot tell a
 * console user from a keys-only user, so the fix starts with a verify step (DECISIONS #54).
 */
public final class IamUserMfaCheck implements Check {

  @Override
  public CheckDefinition definition() {
    return CheckRegistry.IAM_USER_MFA;
  }

  @Override
  public List<Finding> evaluate(Inventory inventory) {
    return inventory.all(Kinds.IAM_USERS).stream()
        .filter(user -> !user.hasMfaDevice())
        .map(user ->
            Findings.of(
                definition(),
                user.arn(),
                CoverageGap.GLOBAL,
                user.name(),
                Map.of("mfaDevices", "0")))
        .toList();
  }
}
