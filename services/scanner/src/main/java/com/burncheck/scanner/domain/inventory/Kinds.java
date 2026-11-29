package com.burncheck.scanner.domain.inventory;

/** Every resource kind the collectors read. */
public final class Kinds {

  public static final ResourceKind<AccountSummary> ACCOUNT_SUMMARY =
      new ResourceKind<>("iam.account-summary", "iam", true, AccountSummary.class);

  public static final ResourceKind<Trail> TRAILS =
      new ResourceKind<>("cloudtrail.trails", "cloudtrail", true, Trail.class);

  public static final ResourceKind<Ec2Instance> EC2_INSTANCES =
      new ResourceKind<>("ec2.instances", "ec2", false, Ec2Instance.class);

  public static final ResourceKind<IamUser> IAM_USERS =
      new ResourceKind<>("iam.users", "iam", true, IamUser.class);

  public static final ResourceKind<S3Bucket> S3_BUCKETS =
      new ResourceKind<>("s3.buckets", "s3", true, S3Bucket.class);

  public static final ResourceKind<AccountPublicAccessBlock> ACCOUNT_PUBLIC_ACCESS_BLOCK =
      new ResourceKind<>(
          "s3.account-public-access-block", "s3", true, AccountPublicAccessBlock.class);

  public static final ResourceKind<Budget> BUDGETS =
      new ResourceKind<>("budgets.budgets", "budgets", true, Budget.class);

  public static final ResourceKind<MetricAlarm> BILLING_REGION_ALARMS =
      new ResourceKind<>("cloudwatch.alarms-us-east-1", "cloudwatch", true, MetricAlarm.class);

  public static final ResourceKind<AccountPlan> ACCOUNT_PLAN =
      new ResourceKind<>("freetier.account-plan", "freetier", true, AccountPlan.class);

  public static final ResourceKind<SecurityGroup> SECURITY_GROUPS =
      new ResourceKind<>("ec2.security-groups", "ec2", false, SecurityGroup.class);

  public static final ResourceKind<NatGateway> NAT_GATEWAYS =
      new ResourceKind<>("ec2.nat-gateways", "ec2", false, NatGateway.class);

  public static final ResourceKind<ElasticIp> ELASTIC_IPS =
      new ResourceKind<>("ec2.addresses", "ec2", false, ElasticIp.class);

  public static final ResourceKind<LoadBalancer> LOAD_BALANCERS =
      new ResourceKind<>("elb.load-balancers", "elasticloadbalancing", false, LoadBalancer.class);

  public static final ResourceKind<EbsVolume> EBS_VOLUMES =
      new ResourceKind<>("ec2.volumes", "ec2", false, EbsVolume.class);

  public static final ResourceKind<EbsSnapshot> EBS_SNAPSHOTS =
      new ResourceKind<>("ec2.snapshots", "ec2", false, EbsSnapshot.class);

  public static final ResourceKind<RdsInstance> RDS_INSTANCES =
      new ResourceKind<>("rds.instances", "rds", false, RdsInstance.class);

  public static final ResourceKind<EksCluster> EKS_CLUSTERS =
      new ResourceKind<>("eks.clusters", "eks", false, EksCluster.class);

  public static final ResourceKind<SageMakerEndpoint> SAGEMAKER_ENDPOINTS =
      new ResourceKind<>("sagemaker.endpoints", "sagemaker", false, SageMakerEndpoint.class);

  public static final ResourceKind<SageMakerNotebook> SAGEMAKER_NOTEBOOKS =
      new ResourceKind<>("sagemaker.notebooks", "sagemaker", false, SageMakerNotebook.class);

  public static final ResourceKind<OpenSearchDomain> OPENSEARCH_DOMAINS =
      new ResourceKind<>("opensearch.domains", "es", false, OpenSearchDomain.class);

  public static final ResourceKind<OpenSearchCollection> OPENSEARCH_COLLECTIONS =
      new ResourceKind<>("aoss.collections", "aoss", false, OpenSearchCollection.class);

  public static final ResourceKind<ElastiCacheCluster> ELASTICACHE_CLUSTERS =
      new ResourceKind<>("elasticache.clusters", "elasticache", false, ElastiCacheCluster.class);

  public static final ResourceKind<LogGroup> LOG_GROUPS =
      new ResourceKind<>("logs.log-groups", "logs", false, LogGroup.class);

  private Kinds() {}
}
