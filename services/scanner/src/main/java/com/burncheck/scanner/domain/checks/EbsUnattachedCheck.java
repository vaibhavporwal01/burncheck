package com.burncheck.scanner.domain.checks;

import com.burncheck.common.checks.CheckDefinition;
import com.burncheck.common.checks.CheckRegistry;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.inventory.EbsVolume;
import com.burncheck.scanner.domain.inventory.Inventory;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.pricing.Estimates;
import com.burncheck.scanner.domain.pricing.PriceTable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** An EBS volume attached to nothing (state available): it still bills for storage. */
public final class EbsUnattachedCheck implements Check {

  @Override
  public CheckDefinition definition() {
    return CheckRegistry.EBS_UNATTACHED;
  }

  @Override
  public List<Finding> evaluate(Inventory inventory) {
    return evaluate(inventory, PriceTable.EMPTY);
  }

  @Override
  public List<Finding> evaluate(Inventory inventory, PriceTable prices) {
    return inventory.all(Kinds.EBS_VOLUMES).stream()
        .filter(volume -> "available".equals(volume.state()))
        .map(volume ->
            finding(inventory, volume).withMonthlyCost(Estimates.ebsVolume(prices, volume)))
        .toList();
  }

  private Finding finding(Inventory inventory, EbsVolume volume) {
    Map<String, String> evidence = new LinkedHashMap<>();
    evidence.put("volumeId", volume.volumeId());
    evidence.put("sizeGib", Integer.toString(volume.sizeGib()));
    evidence.put("volumeType", volume.volumeType());
    return Findings.of(
        definition(),
        "arn:aws:ec2:"
            + volume.region()
            + ":"
            + inventory.accountId()
            + ":volume/"
            + volume.volumeId(),
        volume.region(),
        volume.name(),
        evidence);
  }
}
