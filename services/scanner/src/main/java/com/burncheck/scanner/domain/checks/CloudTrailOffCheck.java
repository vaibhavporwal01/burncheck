package com.burncheck.scanner.domain.checks;

import com.burncheck.common.checks.CheckDefinition;
import com.burncheck.common.checks.CheckRegistry;
import com.burncheck.common.security.UntrustedText;
import com.burncheck.scanner.domain.CoverageGap;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.inventory.Inventory;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.Trail;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * No trail is recording, so there is no record of who did what in the account. One account-level
 * finding, raised only when the trails were actually read.
 */
public final class CloudTrailOffCheck implements Check {

  @Override
  public CheckDefinition definition() {
    return CheckRegistry.CLOUDTRAIL_OFF;
  }

  @Override
  public List<Finding> evaluate(Inventory inventory) {
    if (!inventory.wasCollected(Kinds.TRAILS)) {
      return List.of();
    }
    List<Trail> trails = inventory.all(Kinds.TRAILS);
    if (trails.stream().anyMatch(Trail::logging)) {
      return List.of();
    }
    return List.of(
        new Finding(
            definition().id(),
            definition().severity(),
            "account:" + inventory.accountId() + "|cloudtrail",
            CoverageGap.GLOBAL,
            UntrustedText.of("CloudTrail"),
            Map.of("trails", Integer.toString(trails.size()), "logging", "0"),
            Optional.empty()));
  }
}
