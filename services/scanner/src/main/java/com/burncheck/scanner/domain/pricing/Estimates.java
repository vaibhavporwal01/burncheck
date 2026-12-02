package com.burncheck.scanner.domain.pricing;

import com.burncheck.common.money.CentsRange;
import com.burncheck.common.money.UnitPrice;
import com.burncheck.scanner.domain.inventory.EbsSnapshot;
import com.burncheck.scanner.domain.inventory.EbsVolume;
import com.burncheck.scanner.domain.inventory.Ec2Instance;
import com.burncheck.scanner.domain.inventory.EksCluster;
import com.burncheck.scanner.domain.inventory.ElastiCacheCluster;
import com.burncheck.scanner.domain.inventory.ElasticIp;
import com.burncheck.scanner.domain.inventory.LoadBalancer;
import com.burncheck.scanner.domain.inventory.LogGroup;
import com.burncheck.scanner.domain.inventory.NatGateway;
import com.burncheck.scanner.domain.inventory.OpenSearchCollection;
import com.burncheck.scanner.domain.inventory.OpenSearchDomain;
import com.burncheck.scanner.domain.inventory.RdsInstance;
import com.burncheck.scanner.domain.inventory.SageMakerEndpoint;
import com.burncheck.scanner.domain.inventory.SageMakerNotebook;
import java.math.BigInteger;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Monthly cost of one resource from list prices, in USD cents. Exact when the scan sees everything
 * that drives the bill, a range when it cannot (usage, or a size the read-only role cannot see).
 * Empty when a needed price is missing (new type, new region, or the price table not yet filled).
 *
 * <p>The range bounds below are assumptions about a student account, not facts read from AWS. Each
 * is listed in DECISIONS (prompt 10a), and changing one changes what students see.
 */
public final class Estimates {

  /** NAT data processed per month, unknown without CloudWatch metrics: 0 to 100 GB. */
  static final long NAT_GB_HIGH = 100;

  /** Load balancer capacity units, unknown without metrics: 0 to 1 unit all month. */
  static final long LB_LCU_HIGH = 1;

  /** Classic load balancers bill data instead: 0 to 100 GB. */
  static final long CLASSIC_GB_HIGH = 100;

  /**
   * SageMaker endpoint instance type is in the endpoint config, which the role cannot read: from
   * the smallest real-time instance to a common single-GPU one.
   */
  static final String SAGEMAKER_LOW = "ml.t2.medium";

  static final String SAGEMAKER_HIGH = "ml.g4dn.xlarge";

  /**
   * OpenSearch domains are only listed (es:ListDomainNames), so size is unknown: from one t3.small
   * node to three r6g.large nodes.
   */
  static final String OPENSEARCH_LOW = "t3.small.search";

  static final long OPENSEARCH_LOW_NODES = 1;
  static final String OPENSEARCH_HIGH = "r6g.large.search";
  static final long OPENSEARCH_HIGH_NODES = 3;

  /**
   * OpenSearch Serverless bills OCUs per account and encryption key, at least 0.5 indexing plus 0.5
   * search without redundancy, 1 plus 1 with it (the default). Counted here per collection, so
   * several collections sharing one key are over-counted.
   */
  static final long AOSS_HALF_OCUS_LOW = 1;

  static final long AOSS_HALF_OCUS_HIGH = 2;

  /** RDS engines whose storage is billed by allocated size; Aurora bills by use and is left out. */
  static final Set<String> RDS_ALLOCATED_STORAGE = Set.of("gp2", "gp3", "io1", "io2", "standard");

  private static final BigInteger BYTES_PER_GB = BigInteger.valueOf(1L << 30);

  private Estimates() {}

  public static Optional<CentsRange> ec2(PriceTable prices, Ec2Instance instance) {
    return hourly(
        prices, instance.region(), PriceKeys.EC2, PriceKeys.ec2(instance.instanceType()), 1);
  }

  public static Optional<CentsRange> natGateway(PriceTable prices, NatGateway nat) {
    Optional<UnitPrice> hour = prices.get(nat.region(), PriceKeys.VPC, PriceKeys.NAT_HOUR);
    Optional<UnitPrice> gb = prices.get(nat.region(), PriceKeys.VPC, PriceKeys.NAT_GB);
    if (hour.isEmpty() || gb.isEmpty()) {
      return Optional.empty();
    }
    long fixed = hour.get().monthlyCentsPerHour(1);
    return Optional.of(
        new CentsRange(fixed, fixed + UnitPrice.cents(gb.get().nanoFor(NAT_GB_HIGH))));
  }

  public static Optional<CentsRange> idleIp(PriceTable prices, ElasticIp ip) {
    return hourly(prices, ip.region(), PriceKeys.VPC, PriceKeys.IPV4_IDLE_HOUR, 1);
  }

  public static Optional<CentsRange> loadBalancer(PriceTable prices, LoadBalancer lb) {
    Optional<UnitPrice> hour = prices.get(lb.region(), PriceKeys.ELB, PriceKeys.lbHour(lb.type()));
    if (hour.isEmpty()) {
      return Optional.empty();
    }
    long fixed = hour.get().monthlyCentsPerHour(1);
    Optional<Long> usageHigh =
        "classic".equals(lb.type())
            ? prices
                .get(lb.region(), PriceKeys.ELB, PriceKeys.CLASSIC_GB)
                .map(gb -> UnitPrice.cents(gb.nanoFor(CLASSIC_GB_HIGH)))
            : prices
                .get(lb.region(), PriceKeys.ELB, PriceKeys.lbLcuHour(lb.type()))
                .map(lcu -> lcu.monthlyCentsPerHour(LB_LCU_HIGH));
    return usageHigh.map(high -> new CentsRange(fixed, fixed + high));
  }

  public static Optional<CentsRange> ebsVolume(PriceTable prices, EbsVolume volume) {
    return prices
        .get(volume.region(), PriceKeys.EBS, PriceKeys.volumeGbMonth(volume.volumeType()))
        .map(gbMonth -> CentsRange.exactly(UnitPrice.cents(gbMonth.nanoFor(volume.sizeGib()))));
  }

  /**
   * Snapshots are incremental: an old snapshot may hold little or all of its volume's data, so 0 to
   * its full size.
   */
  public static Optional<CentsRange> snapshot(PriceTable prices, EbsSnapshot snapshot) {
    return prices
        .get(snapshot.region(), PriceKeys.EBS, PriceKeys.SNAPSHOT_GB_MONTH)
        .map(gbMonth -> new CentsRange(0, UnitPrice.cents(gbMonth.nanoFor(snapshot.sizeGib()))));
  }

  /** Instance hours, plus allocated storage for engines that bill it. */
  public static Optional<CentsRange> rds(PriceTable prices, RdsInstance db) {
    Optional<UnitPrice> hour =
        prices.get(
            db.region(),
            PriceKeys.RDS,
            PriceKeys.rdsInstanceHour(db.engine(), db.multiAz(), db.instanceClass()));
    if (hour.isEmpty()) {
      return Optional.empty();
    }
    long nano = Math.multiplyExact(hour.get().nanoFor(1), UnitPrice.HOURS_PER_MONTH);
    if (RDS_ALLOCATED_STORAGE.contains(db.storageType()) && !db.engine().startsWith("aurora")) {
      Optional<UnitPrice> storage =
          prices.get(
              db.region(),
              PriceKeys.RDS,
              PriceKeys.rdsStorageGbMonth(db.multiAz(), db.storageType()));
      if (storage.isEmpty()) {
        return Optional.empty();
      }
      nano = Math.addExact(nano, storage.get().nanoFor(db.allocatedStorageGib()));
    }
    return Optional.of(CentsRange.exactly(UnitPrice.cents(nano)));
  }

  /** Standard support, or standard plus extended support for an old Kubernetes version. */
  public static Optional<CentsRange> eks(PriceTable prices, EksCluster cluster) {
    Optional<UnitPrice> standard =
        prices.get(cluster.region(), PriceKeys.EKS, PriceKeys.EKS_CLUSTER_HOUR);
    Optional<UnitPrice> extended =
        prices.get(cluster.region(), PriceKeys.EKS, PriceKeys.EKS_EXTENDED_SUPPORT_HOUR);
    if (standard.isEmpty() || extended.isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(
        new CentsRange(
            standard.get().monthlyCentsPerHour(1),
            new UnitPrice(Math.addExact(standard.get().nanoUsd(), extended.get().nanoUsd()))
                .monthlyCentsPerHour(1)));
  }

  public static Optional<CentsRange> sageMakerEndpoint(
      PriceTable prices, SageMakerEndpoint endpoint) {
    long count = Math.max(1, endpoint.instanceCount().orElse(1));
    Optional<UnitPrice> low =
        prices.get(endpoint.region(), PriceKeys.SAGEMAKER, PriceKeys.hostingHour(SAGEMAKER_LOW));
    Optional<UnitPrice> high =
        prices.get(endpoint.region(), PriceKeys.SAGEMAKER, PriceKeys.hostingHour(SAGEMAKER_HIGH));
    if (low.isEmpty() || high.isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(
        new CentsRange(
            low.get().monthlyCentsPerHour(count), high.get().monthlyCentsPerHour(count)));
  }

  public static Optional<CentsRange> sageMakerNotebook(
      PriceTable prices, SageMakerNotebook notebook) {
    return hourly(
        prices,
        notebook.region(),
        PriceKeys.SAGEMAKER,
        PriceKeys.notebookHour(notebook.instanceType()),
        1);
  }

  public static Optional<CentsRange> openSearchDomain(PriceTable prices, OpenSearchDomain domain) {
    Optional<UnitPrice> low =
        prices.get(
            domain.region(),
            PriceKeys.OPENSEARCH,
            PriceKeys.openSearchInstanceHour(OPENSEARCH_LOW));
    Optional<UnitPrice> high =
        prices.get(
            domain.region(),
            PriceKeys.OPENSEARCH,
            PriceKeys.openSearchInstanceHour(OPENSEARCH_HIGH));
    if (low.isEmpty() || high.isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(
        new CentsRange(
            low.get().monthlyCentsPerHour(OPENSEARCH_LOW_NODES),
            high.get().monthlyCentsPerHour(OPENSEARCH_HIGH_NODES)));
  }

  public static Optional<CentsRange> openSearchCollection(
      PriceTable prices, OpenSearchCollection collection) {
    Optional<UnitPrice> indexing =
        prices.get(collection.region(), PriceKeys.OPENSEARCH, PriceKeys.AOSS_INDEXING_OCU_HOUR);
    Optional<UnitPrice> search =
        prices.get(collection.region(), PriceKeys.OPENSEARCH, PriceKeys.AOSS_SEARCH_OCU_HOUR);
    if (indexing.isEmpty() || search.isEmpty()) {
      return Optional.empty();
    }
    // Half an OCU each of indexing and search, per step; halve once at the end to stay exact.
    long perHalfStep = Math.addExact(indexing.get().nanoUsd(), search.get().nanoUsd());
    return Optional.of(
        new CentsRange(
            halfOcuMonth(perHalfStep, AOSS_HALF_OCUS_LOW),
            halfOcuMonth(perHalfStep, AOSS_HALF_OCUS_HIGH)));
  }

  public static Optional<CentsRange> elastiCache(PriceTable prices, ElastiCacheCluster cluster) {
    return hourly(
        prices,
        cluster.region(),
        PriceKeys.ELASTICACHE,
        PriceKeys.cacheNodeHour(cluster.engine(), cluster.nodeType()),
        Math.max(1, cluster.nodes()));
  }

  /** Stored bytes of every never-expiring group in one region, at standard storage. */
  public static Optional<CentsRange> logGroups(
      PriceTable prices, String region, List<LogGroup> groups) {
    return prices
        .get(region, PriceKeys.LOGS, PriceKeys.LOGS_STORAGE_GB_MONTH)
        .map(gbMonth -> {
          BigInteger bytes =
              groups.stream()
                  .map(g -> BigInteger.valueOf(Math.max(0, g.storedBytes())))
                  .reduce(BigInteger.ZERO, BigInteger::add);
          BigInteger nano =
              bytes
                  .multiply(BigInteger.valueOf(gbMonth.nanoUsd()))
                  .add(BYTES_PER_GB.shiftRight(1))
                  .divide(BYTES_PER_GB);
          return CentsRange.exactly(UnitPrice.cents(nano.longValueExact()));
        });
  }

  private static long halfOcuMonth(long nanoPerOcuHourBoth, long halfSteps) {
    long nano =
        Math.multiplyExact(
            Math.multiplyExact(nanoPerOcuHourBoth, halfSteps), UnitPrice.HOURS_PER_MONTH);
    return UnitPrice.cents(nano / 2);
  }

  private static Optional<CentsRange> hourly(
      PriceTable prices, String region, String service, String key, long count) {
    return prices
        .get(region, service, key)
        .map(hour -> CentsRange.exactly(hour.monthlyCentsPerHour(count)));
  }
}
