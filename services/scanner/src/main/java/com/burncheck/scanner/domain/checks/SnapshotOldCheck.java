package com.burncheck.scanner.domain.checks;

import com.burncheck.common.checks.CheckDefinition;
import com.burncheck.common.checks.CheckRegistry;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.inventory.EbsSnapshot;
import com.burncheck.scanner.domain.inventory.Inventory;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.pricing.Estimates;
import com.burncheck.scanner.domain.pricing.PriceTable;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** An EBS snapshot the account owns that is older than {@link #MAX_AGE}. */
public final class SnapshotOldCheck implements Check {

  static final Duration MAX_AGE = Duration.ofDays(90);

  @Override
  public CheckDefinition definition() {
    return CheckRegistry.SNAPSHOT_OLD;
  }

  @Override
  public List<Finding> evaluate(Inventory inventory) {
    return evaluate(inventory, PriceTable.EMPTY);
  }

  @Override
  public List<Finding> evaluate(Inventory inventory, PriceTable prices) {
    Instant cutoff = inventory.readAt().minus(MAX_AGE);
    return inventory.all(Kinds.EBS_SNAPSHOTS).stream()
        .filter(s -> s.started().map(t -> t.isBefore(cutoff)).orElse(false))
        .map(s -> finding(inventory, s).withMonthlyCost(Estimates.snapshot(prices, s)))
        .toList();
  }

  private Finding finding(Inventory inventory, EbsSnapshot snapshot) {
    Instant started = snapshot.started().orElseThrow();
    Map<String, String> evidence = new LinkedHashMap<>();
    evidence.put("snapshotId", snapshot.snapshotId());
    evidence.put("sizeGib", Integer.toString(snapshot.sizeGib()));
    evidence.put("started", started.toString());
    evidence.put("ageDays", Long.toString(Duration.between(started, inventory.readAt()).toDays()));
    return Findings.of(
        definition(),
        "arn:aws:ec2:" + snapshot.region() + "::snapshot/" + snapshot.snapshotId(),
        snapshot.region(),
        snapshot.name(),
        evidence);
  }
}
