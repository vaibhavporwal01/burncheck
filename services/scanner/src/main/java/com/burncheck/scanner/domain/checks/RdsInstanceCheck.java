package com.burncheck.scanner.domain.checks;

import com.burncheck.common.checks.CheckDefinition;
import com.burncheck.common.checks.CheckRegistry;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.inventory.Inventory;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.RdsInstance;
import com.burncheck.scanner.domain.pricing.Estimates;
import com.burncheck.scanner.domain.pricing.PriceTable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Every RDS instance not being deleted. A stopped one still bills for storage and restarts after 7
 * days.
 */
public final class RdsInstanceCheck implements Check {

  @Override
  public CheckDefinition definition() {
    return CheckRegistry.RDS_INSTANCE;
  }

  @Override
  public List<Finding> evaluate(Inventory inventory) {
    return evaluate(inventory, PriceTable.EMPTY);
  }

  @Override
  public List<Finding> evaluate(Inventory inventory, PriceTable prices) {
    return inventory.all(Kinds.RDS_INSTANCES).stream()
        .filter(db -> !"deleting".equals(db.status()))
        .map(db -> finding(inventory, db).withMonthlyCost(Estimates.rds(prices, db)))
        .toList();
  }

  private Finding finding(Inventory inventory, RdsInstance db) {
    Map<String, String> evidence = new LinkedHashMap<>();
    evidence.put("engine", db.engine());
    evidence.put("instanceClass", db.instanceClass());
    evidence.put("status", db.status());
    return Findings.of(definition(), db.arn(), db.region(), db.name(), evidence);
  }
}
