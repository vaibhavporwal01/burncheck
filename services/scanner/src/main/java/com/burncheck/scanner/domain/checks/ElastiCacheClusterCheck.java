package com.burncheck.scanner.domain.checks;

import com.burncheck.common.checks.CheckDefinition;
import com.burncheck.common.checks.CheckRegistry;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.inventory.ElastiCacheCluster;
import com.burncheck.scanner.domain.inventory.Inventory;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.pricing.Estimates;
import com.burncheck.scanner.domain.pricing.PriceTable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Every node-based ElastiCache cluster not being deleted. Serverless caches are not listed
 * (coverage note elasticache-serverless-not-checked).
 */
public final class ElastiCacheClusterCheck implements Check {

  @Override
  public CheckDefinition definition() {
    return CheckRegistry.ELASTICACHE_CLUSTER;
  }

  @Override
  public List<Finding> evaluate(Inventory inventory) {
    return evaluate(inventory, PriceTable.EMPTY);
  }

  @Override
  public List<Finding> evaluate(Inventory inventory, PriceTable prices) {
    return inventory.all(Kinds.ELASTICACHE_CLUSTERS).stream()
        .filter(cluster -> !"deleting".equals(cluster.status()))
        .map(cluster ->
            finding(inventory, cluster).withMonthlyCost(Estimates.elastiCache(prices, cluster)))
        .toList();
  }

  private Finding finding(Inventory inventory, ElastiCacheCluster cluster) {
    Map<String, String> evidence = new LinkedHashMap<>();
    evidence.put("engine", cluster.engine());
    evidence.put("nodeType", cluster.nodeType());
    evidence.put("nodes", Integer.toString(cluster.nodes()));
    evidence.put("status", cluster.status());
    return Findings.of(definition(), cluster.arn(), cluster.region(), cluster.name(), evidence);
  }
}
