package com.burncheck.scanner.adapters.collectors;

import com.burncheck.common.security.UntrustedText;
import com.burncheck.scanner.adapters.aws.AwsClients;
import com.burncheck.scanner.domain.inventory.EksCluster;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.ResourceKind;
import java.util.List;

/** eks:ListClusters in one region (names only; DescribeCluster is not in the allowlist). */
public final class EksClusterCollector implements Collector<EksCluster> {

  @Override
  public ResourceKind<EksCluster> kind() {
    return Kinds.EKS_CLUSTERS;
  }

  @Override
  public List<EksCluster> collect(AwsClients clients, String region) {
    return clients.eks(region).listClustersPaginator(r -> {}).clusters().stream()
        .map(name -> new EksCluster(region, name, UntrustedText.of(name)))
        .toList();
  }
}
