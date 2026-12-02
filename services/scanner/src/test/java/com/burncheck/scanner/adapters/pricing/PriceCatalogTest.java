package com.burncheck.scanner.adapters.pricing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.burncheck.common.money.UnitPrice;
import com.burncheck.scanner.application.RefreshPrices;
import com.burncheck.scanner.application.port.PriceTableStore;
import com.burncheck.scanner.domain.pricing.PriceCatalog;
import com.burncheck.scanner.domain.pricing.PriceKeys;
import com.burncheck.scanner.domain.pricing.PriceProduct;
import com.burncheck.scanner.domain.pricing.PriceQuery;
import com.burncheck.scanner.domain.pricing.PriceTable;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Every catalog rule against real Price List products (src/test/resources/pricing). */
class PriceCatalogTest {

  // RefreshPrices writes from parallel virtual threads (PARALLEL_REGIONS), so the capture must be
  // thread-safe: a plain HashMap lost an entry on a CI runner (CI #52, 2026-12-02).
  private static final Map<String, Map<String, UnitPrice>> TABLE = new ConcurrentHashMap<>();

  @BeforeAll
  static void runTheCatalogOverTheFixtures() {
    PriceTableStore capture =
        new PriceTableStore() {
          @Override
          public void write(
              String region, String service, Map<String, UnitPrice> prices, Instant at) {
            TABLE.put(region + "|" + service, prices);
          }

          @Override
          public PriceTable read(Collection<String> regions) {
            throw new UnsupportedOperationException();
          }
        };
    RefreshPrices.Result result =
        new RefreshPrices(
                new PriceFixtures(),
                capture,
                PriceCatalog.QUERIES,
                Clock.fixed(Instant.parse("2026-12-02T00:00:00Z"), ZoneOffset.UTC))
            .run(List.of("ap-south-1", "us-east-1", "eu-west-1"));
    assertEquals(List.of(), result.failed());
  }

  @Test
  void bareUsageTypeStripsOnlyRegionPrefixes() {
    assertEquals("NatGateway-Hours", PriceCatalog.bareUsageType("APS3-NatGateway-Hours"));
    assertEquals("NatGateway-Hours", PriceCatalog.bareUsageType("EU-NatGateway-Hours"));
    assertEquals("BoxUsage:t3.micro", PriceCatalog.bareUsageType("BoxUsage:t3.micro"));
    assertEquals("TS-LoadBalancerUsage", PriceCatalog.bareUsageType("TS-LoadBalancerUsage"));
    assertEquals("Outposts-LCUUsage", PriceCatalog.bareUsageType("USE1-Outposts-LCUUsage"));
  }

  @Test
  void ec2LinuxOnDemandByInstanceType() {
    assertEquals(usd("0.0112"), price("ap-south-1", "ec2", "t3.micro"));
    assertEquals(usd("0.0104"), price("us-east-1", "ec2", "t3.micro"));
  }

  @Test
  void ebsVolumesBySingleAzTypeAndSnapshots() {
    assertEquals(
        Map.of(
            PriceKeys.volumeGbMonth("gp2"),
            usd("0.114"),
            PriceKeys.volumeGbMonth("gp3"),
            usd("0.0912"),
            PriceKeys.volumeGbMonth("io1"),
            usd("0.131"),
            PriceKeys.volumeGbMonth("io2"),
            usd("0.131"),
            PriceKeys.volumeGbMonth("st1"),
            usd("0.051"),
            PriceKeys.volumeGbMonth("sc1"),
            usd("0.0174"),
            PriceKeys.volumeGbMonth("standard"),
            usd("0.08"),
            PriceKeys.SNAPSHOT_GB_MONTH,
            usd("0.05")),
        TABLE.get("ap-south-1|ebs"));
  }

  @Test
  void natGatewayAndIdleIpv4() {
    assertEquals(
        Map.of(
            PriceKeys.NAT_HOUR, usd("0.056"),
            PriceKeys.NAT_GB, usd("0.056"),
            PriceKeys.IPV4_IDLE_HOUR, usd("0.005")),
        TABLE.get("ap-south-1|vpc"));
    // Ireland's prefix is EU-, and provisioned-bandwidth NAT is not the standard price.
    assertEquals(
        Map.of(PriceKeys.NAT_HOUR, usd("0.048"), PriceKeys.NAT_GB, usd("0.048")),
        TABLE.get("eu-west-1|vpc"));
  }

  @Test
  void loadBalancersSkipOutpostsAndTrustStores() {
    assertEquals(
        Map.of(
            PriceKeys.lbHour("application"),
            usd("0.0239"),
            PriceKeys.lbLcuHour("application"),
            usd("0.008"),
            PriceKeys.lbHour("network"),
            usd("0.0239"),
            PriceKeys.lbLcuHour("network"),
            usd("0.006"),
            PriceKeys.lbHour("classic"),
            usd("0.0266"),
            PriceKeys.CLASSIC_GB,
            usd("0.008")),
        TABLE.get("ap-south-1|elb"));
    // us-east-1 has no prefix, so "TS-LoadBalancerUsage" must not be read as the hourly price.
    assertEquals(usd("0.0225"), price("us-east-1", "elb", PriceKeys.lbHour("application")));
  }

  @Test
  void rdsInstancesByEngineAndDeploymentAndStorageByType() {
    Map<String, UnitPrice> rds = TABLE.get("ap-south-1|rds");
    assertEquals(
        usd("0.026"), rds.get(PriceKeys.rdsInstanceHour("postgres", false, "db.t3.micro")));
    assertEquals(usd("0.052"), rds.get(PriceKeys.rdsInstanceHour("postgres", true, "db.t3.micro")));
    assertEquals(usd("0.131"), rds.get(PriceKeys.rdsStorageGbMonth(false, "gp3")));
    assertEquals(usd("0.131"), rds.get(PriceKeys.rdsStorageGbMonth(false, "gp2")));
    assertEquals(usd("0.11"), rds.get(PriceKeys.rdsStorageGbMonth(false, "standard")));
    assertEquals(usd("0.262"), rds.get(PriceKeys.rdsStorageGbMonth(true, "gp2")));
    assertEquals(usd("0.262"), rds.get(PriceKeys.rdsStorageGbMonth(true, "io2")));
    // Multi-AZ clusters (readable standbys) are a different product and are not priced.
    assertTrue(rds.values().stream().noneMatch(usd("0.393")::equals));
  }

  @Test
  void elastiCacheNodesByEngineWithoutExtendedSupport() {
    assertEquals(
        Map.of(
            PriceKeys.cacheNodeHour("redis", "cache.t3.micro"), usd("0.021"),
            PriceKeys.cacheNodeHour("memcached", "cache.t3.micro"), usd("0.021"),
            PriceKeys.cacheNodeHour("valkey", "cache.t3.micro"), usd("0.0168")),
        TABLE.get("ap-south-1|elasticache"));
  }

  @Test
  void sageMakerNotebooksAndHosting() {
    assertEquals(
        Map.of(
            PriceKeys.notebookHour("ml.t3.medium"), usd("0.054"),
            PriceKeys.hostingHour("ml.t2.medium"), usd("0.06")),
        TABLE.get("ap-south-1|sagemaker"));
  }

  @Test
  void openSearchInstancesAndServerlessOcus() {
    assertEquals(
        Map.of(
            PriceKeys.openSearchInstanceHour("t3.small.search"),
            usd("0.053"),
            PriceKeys.AOSS_INDEXING_OCU_HOUR,
            usd("0.2472"),
            PriceKeys.AOSS_SEARCH_OCU_HOUR,
            usd("0.2472")),
        TABLE.get("ap-south-1|opensearch"));
  }

  @Test
  void eksClusterAndExtendedSupport() {
    assertEquals(
        Map.of(
            PriceKeys.EKS_CLUSTER_HOUR, usd("0.10"),
            PriceKeys.EKS_EXTENDED_SUPPORT_HOUR, usd("0.50")),
        TABLE.get("ap-south-1|eks"));
  }

  @Test
  void logsStandardStorageOnly() {
    assertEquals(
        Map.of(PriceKeys.LOGS_STORAGE_GB_MONTH, usd("0.03")), TABLE.get("ap-south-1|logs"));
  }

  @Test
  void aRelabelledUnitIsNeverReadAsAnHourlyPrice() {
    PriceProduct perGb =
        new PriceProduct(
            Map.of("usagetype", "APS3-NatGateway-Hours", "regionCode", "ap-south-1"), "GB", "1.00");
    PriceQuery nat =
        PriceCatalog.QUERIES.stream()
            .filter(q -> q.filters().containsValue("NAT Gateway"))
            .findFirst()
            .orElseThrow();
    assertTrue(nat.keyFor(perGb).isEmpty());
  }

  private static UnitPrice price(String region, String service, String key) {
    return TABLE.get(region + "|" + service).get(key);
  }

  private static UnitPrice usd(String amount) {
    return UnitPrice.ofUsd(amount);
  }
}
