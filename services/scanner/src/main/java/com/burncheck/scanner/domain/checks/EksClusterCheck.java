package com.burncheck.scanner.domain.checks;

import com.burncheck.common.checks.CheckDefinition;
import com.burncheck.common.checks.CheckRegistry;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.inventory.EksCluster;
import com.burncheck.scanner.domain.inventory.Inventory;
import com.burncheck.scanner.domain.inventory.Kinds;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Every EKS cluster: the control plane bills by the hour, plus its nodes. */
public final class EksClusterCheck implements Check {

  @Override
  public CheckDefinition definition() {
    return CheckRegistry.EKS_CLUSTER;
  }

  @Override
  public List<Finding> evaluate(Inventory inventory) {
    return inventory.all(Kinds.EKS_CLUSTERS).stream()
        .filter(cluster -> true)
        .map(cluster -> finding(inventory, cluster))
        .toList();
  }

  private Finding finding(Inventory inventory, EksCluster cluster) {
    Map<String, String> evidence = new LinkedHashMap<>();
    return Findings.of(
        definition(),
        "arn:aws:eks:"
            + cluster.region()
            + ":"
            + inventory.accountId()
            + ":cluster/"
            + cluster.clusterName(),
        cluster.region(),
        cluster.name(),
        evidence);
  }
}
