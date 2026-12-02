package com.burncheck.scanner.domain.pricing;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Every Price List query the pricing job runs per region, and the rules that turn products into
 * price table keys ({@link PriceKeys}).
 *
 * <p>Usage types carry a region prefix that is not regular ({@code APS3-} in Mumbai, {@code EU-} in
 * Ireland, none in N. Virginia), so the job filters by {@code regionCode} and matches the usage
 * type without its prefix ({@link #bareUsageType}). Each rule also checks the unit, so a product
 * AWS re-labels can never be read as an hourly price by mistake. Attribute names and values were
 * checked against the live Price List on 2026-12-02 (fixtures in the tests).
 */
public final class PriceCatalog {

  /** {@code USE1-}, {@code APS3-}, {@code EUC1-}, ... and Ireland's {@code EU-}. */
  private static final Pattern REGION_PREFIX = Pattern.compile("^(?:[A-Z]{3}\\d|EU)-");

  private static final Set<String> HOURS = Set.of("hrs", "hours");
  private static final Set<String> GB_MONTH = Set.of("gb-mo", "gb-month");
  private static final Set<String> GB = Set.of("gb");
  private static final Set<String> LCU_HOURS = Set.of("lcu-hrs");
  private static final Set<String> OCU_HOURS = Set.of("ocu-hours");

  /** Price List engine names → RDS {@code Engine} values; other engines are not priced. */
  static final Map<String, String> RDS_ENGINES =
      Map.of(
          "MySQL", "mysql",
          "PostgreSQL", "postgres",
          "MariaDB", "mariadb",
          "Aurora MySQL", "aurora-mysql",
          "Aurora PostgreSQL", "aurora-postgresql");

  /** Bare RDS storage usage types → RDS {@code StorageType}. */
  private static final Map<String, String> RDS_STORAGE =
      Map.of(
          "GP2-Storage", "gp2",
          "GP3-Storage", "gp3",
          "PIOPS-Storage", "io1",
          "PIOPS-Storage-IO2", "io2",
          "StorageUsage", "standard");

  private static final Map<String, String> LB_FAMILIES =
      Map.of(
          "Load Balancer-Application", "application",
          "Load Balancer-Network", "network",
          "Load Balancer-Gateway", "gateway");

  public static final List<PriceQuery> QUERIES = queries();

  private PriceCatalog() {}

  public static String bareUsageType(String usageType) {
    return REGION_PREFIX.matcher(usageType).replaceFirst("");
  }

  private static List<PriceQuery> queries() {
    List<PriceQuery> all = new java.util.ArrayList<>();

    all.add(
        new PriceQuery(
            PriceKeys.EC2,
            "AmazonEC2",
            Map.of(
                "productFamily", "Compute Instance",
                "operatingSystem", "Linux",
                "tenancy", "Shared",
                "preInstalledSw", "NA",
                "capacitystatus", "Used",
                "licenseModel", "No License required"),
            p ->
                p.usage().startsWith("BoxUsage:") && unit(p, HOURS)
                    ? key(PriceKeys.ec2(p.attribute("instanceType")))
                    : Optional.empty()));

    all.add(
        new PriceQuery(
            PriceKeys.EBS,
            "AmazonEC2",
            Map.of("productFamily", "Storage"),
            p ->
                (p.usage().equals("EBS:VolumeUsage") || p.usage().startsWith("EBS:VolumeUsage."))
                        && !p.usage().contains("MULTI_AZ")
                        && unit(p, GB_MONTH)
                    ? key(PriceKeys.volumeGbMonth(p.attribute("volumeApiName")))
                    : Optional.empty()));
    all.add(
        new PriceQuery(
            PriceKeys.EBS,
            "AmazonEC2",
            Map.of("productFamily", "Storage Snapshot"),
            p ->
                p.usage().equals("EBS:SnapshotUsage") && unit(p, GB_MONTH)
                    ? key(PriceKeys.SNAPSHOT_GB_MONTH)
                    : Optional.empty()));

    all.add(
        new PriceQuery(
            PriceKeys.VPC,
            "AmazonEC2",
            Map.of("productFamily", "NAT Gateway", "operation", "NatGateway"),
            p -> {
              if (p.usage().equals("NatGateway-Hours") && unit(p, HOURS)) {
                return key(PriceKeys.NAT_HOUR);
              }
              if (p.usage().equals("NatGateway-Bytes") && unit(p, GB)) {
                return key(PriceKeys.NAT_GB);
              }
              return Optional.empty();
            }));
    all.add(
        new PriceQuery(
            PriceKeys.VPC,
            "AmazonVPC",
            Map.of("group", "VPCPublicIPv4Address"),
            p ->
                p.usage().equals("PublicIPv4:IdleAddress") && unit(p, HOURS)
                    ? key(PriceKeys.IPV4_IDLE_HOUR)
                    : Optional.empty()));

    LB_FAMILIES.forEach((family, type) ->
        all.add(
            new PriceQuery(
                PriceKeys.ELB,
                "AWSELB",
                Map.of("productFamily", family),
                p -> {
                  if (p.usage().equals("LoadBalancerUsage") && unit(p, HOURS)) {
                    return key(PriceKeys.lbHour(type));
                  }
                  if (p.usage().equals("LCUUsage") && unit(p, LCU_HOURS)) {
                    return key(PriceKeys.lbLcuHour(type));
                  }
                  return Optional.empty();
                })));
    all.add(
        new PriceQuery(
            PriceKeys.ELB,
            "AWSELB",
            Map.of("productFamily", "Load Balancer"),
            p -> {
              if (p.usage().equals("LoadBalancerUsage") && unit(p, HOURS)) {
                return key(PriceKeys.lbHour("classic"));
              }
              if (p.usage().equals("DataProcessing-Bytes") && unit(p, GB)) {
                return key(PriceKeys.CLASSIC_GB);
              }
              return Optional.empty();
            }));

    RDS_ENGINES.forEach((priceListEngine, engine) ->
        all.add(
            new PriceQuery(
                PriceKeys.RDS,
                "AmazonRDS",
                Map.of(
                    "productFamily", "Database Instance",
                    "databaseEngine", priceListEngine,
                    "licenseModel", "No license required"),
                p -> {
                  if (!unit(p, HOURS)) {
                    return Optional.empty();
                  }
                  String cls = p.attribute("instanceType");
                  if (p.usage().startsWith("InstanceUsage:")) {
                    return key(PriceKeys.rdsInstanceHour(engine, false, cls));
                  }
                  if (p.usage().startsWith("Multi-AZUsage:")) {
                    return key(PriceKeys.rdsInstanceHour(engine, true, cls));
                  }
                  return Optional.empty();
                })));
    all.add(
        new PriceQuery(
            PriceKeys.RDS,
            "AmazonRDS",
            Map.of("productFamily", "Database Storage", "databaseEngine", "MySQL"),
            p -> {
              if (!unit(p, GB_MONTH) || !p.usage().startsWith("RDS:")) {
                return Optional.empty();
              }
              String rest = p.usage().substring("RDS:".length());
              boolean multi = rest.startsWith("Multi-AZ-");
              String type = RDS_STORAGE.get(multi ? rest.substring("Multi-AZ-".length()) : rest);
              return type == null
                  ? Optional.empty()
                  : key(PriceKeys.rdsStorageGbMonth(multi, type));
            }));

    all.add(
        new PriceQuery(
            PriceKeys.ELASTICACHE,
            "AmazonElastiCache",
            Map.of("productFamily", "Cache Instance"),
            p ->
                p.usage().startsWith("NodeUsage:") && unit(p, HOURS)
                    ? key(
                        PriceKeys.cacheNodeHour(
                            p.attribute("cacheEngine").toLowerCase(java.util.Locale.ROOT),
                            p.attribute("instanceType")))
                    : Optional.empty()));

    for (String component : List.of("Notebook", "Hosting")) {
      all.add(
          new PriceQuery(
              PriceKeys.SAGEMAKER,
              "AmazonSageMaker",
              Map.of("productFamily", "ML Instance", "component", component),
              p -> {
                String type = p.attribute("instanceType");
                String suffix = "-" + component;
                if (!unit(p, HOURS) || !type.endsWith(suffix)) {
                  return Optional.empty();
                }
                String bare = type.substring(0, type.length() - suffix.length());
                return key(
                    component.equals("Notebook")
                        ? PriceKeys.notebookHour(bare)
                        : PriceKeys.hostingHour(bare));
              }));
    }

    all.add(
        new PriceQuery(
            PriceKeys.OPENSEARCH,
            "AmazonES",
            Map.of("productFamily", "Amazon OpenSearch Service Instance"),
            p ->
                p.usage().startsWith("ESInstance:") && unit(p, HOURS)
                    ? key(PriceKeys.openSearchInstanceHour(p.attribute("instanceType")))
                    : Optional.empty()));
    all.add(
        new PriceQuery(
            PriceKeys.OPENSEARCH,
            "AmazonES",
            Map.of("productFamily", "Amazon OpenSearch Service Serverless"),
            p -> {
              if (!unit(p, OCU_HOURS)) {
                return Optional.empty();
              }
              return switch (p.usage()) {
                case "IndexingOCU" -> key(PriceKeys.AOSS_INDEXING_OCU_HOUR);
                case "SearchOCU" -> key(PriceKeys.AOSS_SEARCH_OCU_HOUR);
                default -> Optional.empty();
              };
            }));

    all.add(
        new PriceQuery(
            PriceKeys.EKS,
            "AmazonEKS",
            Map.of("operation", "CreateOperation"),
            p ->
                p.usage().equals("AmazonEKS-Hours:perCluster") && unit(p, HOURS)
                    ? key(PriceKeys.EKS_CLUSTER_HOUR)
                    : Optional.empty()));
    all.add(
        new PriceQuery(
            PriceKeys.EKS,
            "AmazonEKS",
            Map.of("operation", "ExtendedSupport"),
            p ->
                p.usage().equals("AmazonEKS-Hours:extendedSupport") && unit(p, HOURS)
                    ? key(PriceKeys.EKS_EXTENDED_SUPPORT_HOUR)
                    : Optional.empty()));

    all.add(
        new PriceQuery(
            PriceKeys.LOGS,
            "AmazonCloudWatch",
            Map.of("productFamily", "Storage Snapshot"),
            p ->
                p.usage().equals("TimedStorage-ByteHrs") && unit(p, GB_MONTH)
                    ? key(PriceKeys.LOGS_STORAGE_GB_MONTH)
                    : Optional.empty()));

    return List.copyOf(all);
  }

  private static boolean unit(PriceProduct product, Set<String> units) {
    return units.contains(product.unit().toLowerCase(java.util.Locale.ROOT));
  }

  private static Optional<String> key(String key) {
    return key.isBlank() || key.endsWith("|") ? Optional.empty() : Optional.of(key);
  }
}
