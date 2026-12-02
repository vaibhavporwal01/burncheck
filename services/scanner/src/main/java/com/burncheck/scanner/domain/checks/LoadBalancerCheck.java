package com.burncheck.scanner.domain.checks;

import com.burncheck.common.checks.CheckDefinition;
import com.burncheck.common.checks.CheckRegistry;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.inventory.Inventory;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.LoadBalancer;
import com.burncheck.scanner.domain.pricing.Estimates;
import com.burncheck.scanner.domain.pricing.PriceTable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Every load balancer, classic or v2: each bills by the hour even with no targets. */
public final class LoadBalancerCheck implements Check {

  @Override
  public CheckDefinition definition() {
    return CheckRegistry.LOAD_BALANCER;
  }

  @Override
  public List<Finding> evaluate(Inventory inventory) {
    return evaluate(inventory, PriceTable.EMPTY);
  }

  @Override
  public List<Finding> evaluate(Inventory inventory, PriceTable prices) {
    return inventory.all(Kinds.LOAD_BALANCERS).stream()
        .filter(lb -> true)
        .map(lb -> finding(inventory, lb).withMonthlyCost(Estimates.loadBalancer(prices, lb)))
        .toList();
  }

  private Finding finding(Inventory inventory, LoadBalancer lb) {
    Map<String, String> evidence = new LinkedHashMap<>();
    evidence.put("type", lb.type());
    evidence.put("state", lb.state());
    return Findings.of(definition(), lb.key(), lb.region(), lb.name(), evidence);
  }
}
