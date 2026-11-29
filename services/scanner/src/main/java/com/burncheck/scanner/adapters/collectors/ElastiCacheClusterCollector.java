package com.burncheck.scanner.adapters.collectors;

import com.burncheck.common.security.UntrustedText;
import com.burncheck.scanner.adapters.aws.AwsClients;
import com.burncheck.scanner.domain.inventory.ElastiCacheCluster;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.ResourceKind;
import java.util.List;

/** elasticache:DescribeCacheClusters in one region (node-based clusters; not Serverless caches). */
public final class ElastiCacheClusterCollector implements Collector<ElastiCacheCluster> {

  @Override
  public ResourceKind<ElastiCacheCluster> kind() {
    return Kinds.ELASTICACHE_CLUSTERS;
  }

  @Override
  public List<ElastiCacheCluster> collect(AwsClients clients, String region) {
    return clients
        .elastiCache(region)
        .describeCacheClustersPaginator(r -> {})
        .cacheClusters()
        .stream()
        .map(c ->
            new ElastiCacheCluster(
                region,
                c.arn(),
                UntrustedText.of(c.cacheClusterId()),
                c.engine(),
                c.cacheNodeType(),
                c.cacheClusterStatus(),
                c.numCacheNodes() == null ? 0 : c.numCacheNodes()))
        .toList();
  }
}
