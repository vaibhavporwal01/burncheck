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

/**
 * No CloudWatch alarm in us-east-1 watches AWS/Billing EstimatedCharges, directly or in metric
 * math. Raised only when the alarms were actually read.
 */
public final class BillingAlarmMissingCheck implements Check {

  static final String BILLING_METRIC = "AWS/Billing|EstimatedCharges";

  @Override
  public CheckDefinition definition() {
    return CheckRegistry.BILLING_ALARM_MISSING;
  }

  @Override
  public List<Finding> evaluate(Inventory inventory) {
    if (!inventory.wasCollected(Kinds.BILLING_REGION_ALARMS)) {
      return List.of();
    }
    boolean any =
        inventory.all(Kinds.BILLING_REGION_ALARMS).stream()
            .anyMatch(alarm -> alarm.metrics().contains(BILLING_METRIC));
    if (any) {
      return List.of();
    }
    return List.of(
        Findings.of(
            definition(),
            "account:" + inventory.accountId() + "|billing-alarm",
            CoverageGap.GLOBAL,
            UntrustedText.of("Billing alarm"),
            Map.of(
                "alarmsInUsEast1",
                Integer.toString(inventory.all(Kinds.BILLING_REGION_ALARMS).size()),
                "billingAlarms",
                "0")));
  }
}
