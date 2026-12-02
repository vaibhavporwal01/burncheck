package com.burncheck.scanner.domain.pricing;

/**
 * Names of the price table's services ({@code sk}) and keys, shared by the pricing job that writes
 * them and the estimates that read them. Each key's unit is fixed: {@code -hour} keys are per hour,
 * {@code -gb-month} per GB-month, {@code -gb} per GB.
 */
public final class PriceKeys {

  public static final String EC2 = "ec2";
  public static final String EBS = "ebs";
  public static final String VPC = "vpc";
  public static final String ELB = "elb";
  public static final String RDS = "rds";
  public static final String ELASTICACHE = "elasticache";
  public static final String SAGEMAKER = "sagemaker";
  public static final String OPENSEARCH = "opensearch";
  public static final String EKS = "eks";
  public static final String LOGS = "logs";

  // vpc
  public static final String NAT_HOUR = "nat-hour";
  public static final String NAT_GB = "nat-gb";
  public static final String IPV4_IDLE_HOUR = "ipv4-idle-hour";

  // ebs
  public static final String SNAPSHOT_GB_MONTH = "snapshot-gb-month";

  // eks
  public static final String EKS_CLUSTER_HOUR = "cluster-hour";
  public static final String EKS_EXTENDED_SUPPORT_HOUR = "extended-support-hour";

  // opensearch serverless
  public static final String AOSS_INDEXING_OCU_HOUR = "serverless-indexing-ocu-hour";
  public static final String AOSS_SEARCH_OCU_HOUR = "serverless-search-ocu-hour";

  // logs
  public static final String LOGS_STORAGE_GB_MONTH = "storage-gb-month";

  private PriceKeys() {}

  /** EC2: Linux, shared tenancy, on-demand, per hour. Key is the instance type, e.g. t3.micro. */
  public static String ec2(String instanceType) {
    return instanceType;
  }

  /** EBS volume storage per GB-month, by volume type (gp2, gp3, io1, io2, st1, sc1, standard). */
  public static String volumeGbMonth(String volumeType) {
    return "volume-gb-month|" + volumeType;
  }

  /** Load balancer per hour, by type (application, network, gateway, classic). */
  public static String lbHour(String type) {
    return type + "-hour";
  }

  /** One load balancer capacity unit per hour (LCU, NLCU, GLCU), by type. */
  public static String lbLcuHour(String type) {
    return type + "-lcu-hour";
  }

  /** Classic load balancers bill data per GB instead of capacity units. */
  public static final String CLASSIC_GB = "classic-gb";

  /** RDS instance per hour: engine as RDS names it (mysql, postgres, ...), single or multi AZ. */
  public static String rdsInstanceHour(String engine, boolean multiAz, String instanceClass) {
    return engine + "|" + (multiAz ? "multi" : "single") + "|" + instanceClass;
  }

  /** RDS storage per GB-month by storage type (gp2, gp3, io1, io2, standard). */
  public static String rdsStorageGbMonth(boolean multiAz, String storageType) {
    return "storage|" + (multiAz ? "multi" : "single") + "|" + storageType;
  }

  /** ElastiCache node per hour: engine (redis, valkey, memcached) and node type. */
  public static String cacheNodeHour(String engine, String nodeType) {
    return engine + "|" + nodeType;
  }

  public static String notebookHour(String instanceType) {
    return "notebook|" + instanceType;
  }

  public static String hostingHour(String instanceType) {
    return "hosting|" + instanceType;
  }

  /** OpenSearch domain instance per hour, e.g. t3.small.search. */
  public static String openSearchInstanceHour(String instanceType) {
    return "instance|" + instanceType;
  }
}
