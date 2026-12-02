package com.burncheck.scanner.domain.pricing;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.burncheck.common.money.CentsRange;
import com.burncheck.common.money.UnitPrice;
import com.burncheck.common.security.UntrustedText;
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
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * Every estimate against ap-south-1 list prices from the Price List fixtures (2026-12-02). Expected
 * values are worked by hand: hourly × 730, GB-month × size, rounded to cents once.
 */
class EstimatesTest {

  static final String R = "ap-south-1";
  private static final UntrustedText N = UntrustedText.of("n");

  static final PriceTable PRICES =
      PriceTable.builder()
          .put(R, PriceKeys.EC2, "t3.micro", usd("0.0112"))
          .put(R, PriceKeys.VPC, PriceKeys.NAT_HOUR, usd("0.056"))
          .put(R, PriceKeys.VPC, PriceKeys.NAT_GB, usd("0.056"))
          .put(R, PriceKeys.VPC, PriceKeys.IPV4_IDLE_HOUR, usd("0.005"))
          .put(R, PriceKeys.ELB, PriceKeys.lbHour("application"), usd("0.0239"))
          .put(R, PriceKeys.ELB, PriceKeys.lbLcuHour("application"), usd("0.008"))
          .put(R, PriceKeys.ELB, PriceKeys.lbHour("classic"), usd("0.0266"))
          .put(R, PriceKeys.ELB, PriceKeys.CLASSIC_GB, usd("0.008"))
          .put(R, PriceKeys.EBS, PriceKeys.volumeGbMonth("gp3"), usd("0.0912"))
          .put(R, PriceKeys.EBS, PriceKeys.SNAPSHOT_GB_MONTH, usd("0.05"))
          .put(
              R,
              PriceKeys.RDS,
              PriceKeys.rdsInstanceHour("postgres", false, "db.t3.micro"),
              usd("0.026"))
          .put(
              R,
              PriceKeys.RDS,
              PriceKeys.rdsInstanceHour("postgres", true, "db.t3.micro"),
              usd("0.052"))
          .put(R, PriceKeys.RDS, PriceKeys.rdsStorageGbMonth(false, "gp3"), usd("0.131"))
          .put(R, PriceKeys.RDS, PriceKeys.rdsStorageGbMonth(true, "gp3"), usd("0.262"))
          .put(
              R,
              PriceKeys.RDS,
              PriceKeys.rdsInstanceHour("aurora-postgresql", false, "db.t3.medium"),
              usd("0.118"))
          .put(R, PriceKeys.EKS, PriceKeys.EKS_CLUSTER_HOUR, usd("0.10"))
          .put(R, PriceKeys.EKS, PriceKeys.EKS_EXTENDED_SUPPORT_HOUR, usd("0.50"))
          .put(R, PriceKeys.SAGEMAKER, PriceKeys.hostingHour("ml.t2.medium"), usd("0.06"))
          .put(R, PriceKeys.SAGEMAKER, PriceKeys.hostingHour("ml.g4dn.xlarge"), usd("0.8106"))
          .put(R, PriceKeys.SAGEMAKER, PriceKeys.notebookHour("ml.t3.medium"), usd("0.054"))
          .put(
              R,
              PriceKeys.OPENSEARCH,
              PriceKeys.openSearchInstanceHour("t3.small.search"),
              usd("0.053"))
          .put(
              R,
              PriceKeys.OPENSEARCH,
              PriceKeys.openSearchInstanceHour("r6g.large.search"),
              usd("0.108"))
          .put(R, PriceKeys.OPENSEARCH, PriceKeys.AOSS_INDEXING_OCU_HOUR, usd("0.2472"))
          .put(R, PriceKeys.OPENSEARCH, PriceKeys.AOSS_SEARCH_OCU_HOUR, usd("0.2472"))
          .put(
              R,
              PriceKeys.ELASTICACHE,
              PriceKeys.cacheNodeHour("redis", "cache.t3.micro"),
              usd("0.021"))
          .put(R, PriceKeys.LOGS, PriceKeys.LOGS_STORAGE_GB_MONTH, usd("0.03"))
          .build();

  @Test
  void ec2ByInstanceType() {
    // 0.0112 × 730 = 8.176
    assertEquals(exact(818), Estimates.ec2(PRICES, ec2("t3.micro")));
    assertEquals(Optional.empty(), Estimates.ec2(PRICES, ec2("t9.giant")));
    assertEquals(Optional.empty(), Estimates.ec2(PriceTable.EMPTY, ec2("t3.micro")));
  }

  @Test
  void natIsHoursPlusZeroToOneHundredGb() {
    // 0.056 × 730 = 40.88; + 100 GB × 0.056 = 5.60
    assertEquals(
        range(4088, 4648),
        Estimates.natGateway(PRICES, new NatGateway(R, "nat-1", N, "available")));
  }

  @Test
  void idleIpIsOneAddressAllMonth() {
    // 0.005 × 730 = 3.65
    assertEquals(
        exact(365),
        Estimates.idleIp(PRICES, new ElasticIp(R, "eipalloc-1", "3.3.3.3", N, Optional.empty())));
  }

  @Test
  void loadBalancersAreHoursPlusUsage() {
    // ALB: 0.0239 × 730 = 17.447 → 1745; + 1 LCU × 0.008 × 730 = 5.84
    assertEquals(
        range(1745, 2329),
        Estimates.loadBalancer(PRICES, new LoadBalancer(R, "arn:alb", N, "application", "active")));
    // Classic: 0.0266 × 730 = 19.418 → 1942; + 100 GB × 0.008 = 0.80
    assertEquals(
        range(1942, 2022),
        Estimates.loadBalancer(PRICES, new LoadBalancer(R, "k", N, "classic", "active")));
    assertEquals(
        Optional.empty(),
        Estimates.loadBalancer(PRICES, new LoadBalancer(R, "arn:gwlb", N, "gateway", "active")));
  }

  @Test
  void ebsVolumeIsSizeTimesTypePrice() {
    // 8 GiB × 0.0912 = 0.7296
    assertEquals(
        exact(73),
        Estimates.ebsVolume(PRICES, new EbsVolume(R, "vol-1", N, "available", 8, "gp3")));
  }

  @Test
  void snapshotIsZeroToItsFullSize() {
    // 30 GiB × 0.05 = 1.50
    assertEquals(
        range(0, 150),
        Estimates.snapshot(
            PRICES, new EbsSnapshot(R, "snap-1", N, Optional.of(Instant.EPOCH), 30)));
  }

  @Test
  void rdsIsInstancePlusAllocatedStorage() {
    // 0.026 × 730 = 18.98; + 20 GiB × 0.131 = 2.62
    assertEquals(exact(2160), Estimates.rds(PRICES, rds("postgres", false, "gp3")));
    // Multi-AZ: 0.052 × 730 = 37.96; + 20 × 0.262 = 5.24
    assertEquals(exact(4320), Estimates.rds(PRICES, rds("postgres", true, "gp3")));
    // Aurora bills storage by use, which the scan cannot see: the instance alone.
    assertEquals(
        exact(8614),
        Estimates.rds(
            PRICES,
            new RdsInstance(
                R,
                "arn:a",
                N,
                "aurora-postgresql",
                "db.t3.medium",
                "available",
                false,
                1,
                "aurora")));
    // A storage type with no price leaves the whole estimate out rather than half of it.
    assertEquals(Optional.empty(), Estimates.rds(PRICES, rds("postgres", false, "io2")));
    assertEquals(Optional.empty(), Estimates.rds(PRICES, rds("oracle-se2", false, "gp3")));
  }

  @Test
  void eksIsStandardToExtendedSupport() {
    // 0.10 × 730 = 73.00; (0.10 + 0.50) × 730 = 438.00
    assertEquals(range(7300, 43_800), Estimates.eks(PRICES, new EksCluster(R, "demo", N)));
  }

  @Test
  void sageMakerEndpointIsCountTimesSmallToGpu() {
    // 2 × 0.06 × 730 = 87.60; 2 × 0.8106 × 730 = 1183.476
    assertEquals(
        range(8760, 118_348),
        Estimates.sageMakerEndpoint(
            PRICES, new SageMakerEndpoint(R, "arn:e", N, "InService", Optional.of(2))));
    // An unknown count is at least one instance.
    assertEquals(
        range(4380, 59_174),
        Estimates.sageMakerEndpoint(
            PRICES, new SageMakerEndpoint(R, "arn:e", N, "InService", Optional.empty())));
  }

  @Test
  void sageMakerNotebookByType() {
    // 0.054 × 730 = 39.42
    assertEquals(
        exact(3942),
        Estimates.sageMakerNotebook(
            PRICES, new SageMakerNotebook(R, "arn:n", N, "InService", "ml.t3.medium")));
  }

  @Test
  void openSearchDomainIsOneSmallToThreeLarge() {
    // 0.053 × 730 = 38.69; 3 × 0.108 × 730 = 236.52
    assertEquals(
        range(3869, 23_652),
        Estimates.openSearchDomain(PRICES, new OpenSearchDomain(R, "d", N, "OpenSearch")));
  }

  @Test
  void openSearchServerlessIsOneToTwoOcus() {
    // (0.5 + 0.5) × 0.2472 × 730 = 180.456; double = 360.912
    assertEquals(
        range(18_046, 36_091),
        Estimates.openSearchCollection(PRICES, new OpenSearchCollection(R, "arn:c", N, "ACTIVE")));
  }

  @Test
  void elastiCacheIsNodesTimesNodePrice() {
    // 2 × 0.021 × 730 = 30.66
    assertEquals(
        exact(3066),
        Estimates.elastiCache(
            PRICES,
            new ElastiCacheCluster(R, "arn:c", N, "redis", "cache.t3.micro", "available", 2)));
  }

  @Test
  void logGroupsAreStoredGibTimesStoragePrice() {
    long gib = 1L << 30;
    // 50 GiB in total × 0.03 = 1.50
    assertEquals(
        exact(150),
        Estimates.logGroups(
            PRICES,
            R,
            List.of(
                new LogGroup(R, "a", N, Optional.empty(), 20 * gib),
                new LogGroup(R, "b", N, Optional.empty(), 30 * gib))));
    assertEquals(exact(0), Estimates.logGroups(PRICES, R, List.of()));
  }

  private static RdsInstance rds(String engine, boolean multiAz, String storage) {
    return new RdsInstance(
        R, "arn:db", N, engine, "db.t3.micro", "available", multiAz, 20, storage);
  }

  private static Ec2Instance ec2(String type) {
    return new Ec2Instance(R, "i-1", N, type, "running", Optional.empty(), List.of());
  }

  private static UnitPrice usd(String amount) {
    return UnitPrice.ofUsd(amount);
  }

  private static Optional<CentsRange> exact(long cents) {
    return Optional.of(CentsRange.exactly(cents));
  }

  private static Optional<CentsRange> range(long low, long high) {
    return Optional.of(new CentsRange(low, high));
  }
}
