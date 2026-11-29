package com.burncheck.scanner.adapters.aws;

import software.amazon.awssdk.services.budgets.BudgetsClient;
import software.amazon.awssdk.services.cloudtrail.CloudTrailClient;
import software.amazon.awssdk.services.cloudwatch.CloudWatchClient;
import software.amazon.awssdk.services.cloudwatchlogs.CloudWatchLogsClient;
import software.amazon.awssdk.services.ec2.Ec2Client;
import software.amazon.awssdk.services.eks.EksClient;
import software.amazon.awssdk.services.elasticache.ElastiCacheClient;
import software.amazon.awssdk.services.elasticloadbalancing.ElasticLoadBalancingClient;
import software.amazon.awssdk.services.elasticloadbalancingv2.ElasticLoadBalancingV2Client;
import software.amazon.awssdk.services.freetier.FreeTierClient;
import software.amazon.awssdk.services.iam.IamClient;
import software.amazon.awssdk.services.opensearch.OpenSearchClient;
import software.amazon.awssdk.services.opensearchserverless.OpenSearchServerlessClient;
import software.amazon.awssdk.services.rds.RdsClient;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3control.S3ControlClient;
import software.amazon.awssdk.services.sagemaker.SageMakerClient;

/**
 * SDK clients for one assumed-role session, one per service and region, created on first use.
 * Collectors get their clients here, so tests can hand them stubs. Account-wide services (IAM,
 * Budgets, Free Tier, S3 Control) take no region.
 */
public interface AwsClients extends AutoCloseable {

  /** The scanned account, needed by APIs that take an account id (Budgets, S3 Control). */
  String accountId();

  Ec2Client ec2(String region);

  IamClient iam();

  CloudTrailClient cloudTrail(String region);

  S3Client s3(String region);

  S3ControlClient s3Control();

  BudgetsClient budgets();

  CloudWatchClient cloudWatch(String region);

  FreeTierClient freeTier();

  ElasticLoadBalancingClient elb(String region);

  ElasticLoadBalancingV2Client elbV2(String region);

  RdsClient rds(String region);

  EksClient eks(String region);

  SageMakerClient sageMaker(String region);

  OpenSearchClient openSearch(String region);

  OpenSearchServerlessClient openSearchServerless(String region);

  ElastiCacheClient elastiCache(String region);

  CloudWatchLogsClient logs(String region);

  @Override
  void close();
}
