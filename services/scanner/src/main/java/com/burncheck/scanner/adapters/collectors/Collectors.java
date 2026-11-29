package com.burncheck.scanner.adapters.collectors;

import java.util.List;

/** Every collector, split by how often it runs. */
public final class Collectors {

  /** Run once per scan, in the control region. */
  public static final List<Collector<?>> GLOBAL =
      List.of(
          new AccountSummaryCollector(),
          new TrailCollector(),
          new IamUserCollector(),
          new S3BucketCollector(),
          new AccountPublicAccessBlockCollector(),
          new BudgetCollector(),
          new BillingRegionAlarmCollector(),
          new AccountPlanCollector());

  /** Run once per enabled region. */
  public static final List<Collector<?>> REGIONAL =
      List.of(
          new Ec2InstanceCollector(),
          new SecurityGroupCollector(),
          new NatGatewayCollector(),
          new ElasticIpCollector(),
          new LoadBalancerCollector(),
          new EbsVolumeCollector(),
          new EbsSnapshotCollector(),
          new RdsInstanceCollector(),
          new EksClusterCollector(),
          new SageMakerEndpointCollector(),
          new SageMakerNotebookCollector(),
          new OpenSearchDomainCollector(),
          new OpenSearchCollectionCollector(),
          new ElastiCacheClusterCollector(),
          new LogGroupCollector());

  private Collectors() {}
}
