package com.burncheck.scanner.adapters.aws;

import java.util.HashMap;
import java.util.Map;
import software.amazon.awssdk.awscore.exception.AwsErrorDetails;
import software.amazon.awssdk.awscore.exception.AwsServiceException;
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

/** Hands collectors stub SDK clients that return fixture responses. */
public final class StubClients implements AwsClients {

  public static final String ACCOUNT = "111122223333";

  public final Map<String, Ec2Client> ec2 = new HashMap<>();
  public final Map<String, CloudTrailClient> cloudTrail = new HashMap<>();
  public final Map<String, S3Client> s3 = new HashMap<>();
  public final Map<String, CloudWatchClient> cloudWatch = new HashMap<>();
  public final Map<String, ElasticLoadBalancingClient> elb = new HashMap<>();
  public final Map<String, ElasticLoadBalancingV2Client> elbV2 = new HashMap<>();
  public final Map<String, RdsClient> rds = new HashMap<>();
  public final Map<String, EksClient> eks = new HashMap<>();
  public final Map<String, SageMakerClient> sageMaker = new HashMap<>();
  public final Map<String, OpenSearchClient> openSearch = new HashMap<>();
  public final Map<String, OpenSearchServerlessClient> openSearchServerless = new HashMap<>();
  public final Map<String, ElastiCacheClient> elastiCache = new HashMap<>();
  public final Map<String, CloudWatchLogsClient> logs = new HashMap<>();
  public IamClient iam;
  public S3ControlClient s3Control;
  public BudgetsClient budgets;
  public FreeTierClient freeTier;
  public boolean closed;

  @Override
  public String accountId() {
    return ACCOUNT;
  }

  @Override
  public Ec2Client ec2(String region) {
    return require(ec2.get(region), "ec2 " + region);
  }

  @Override
  public IamClient iam() {
    return require(iam, "iam");
  }

  @Override
  public CloudTrailClient cloudTrail(String region) {
    return require(cloudTrail.get(region), "cloudtrail " + region);
  }

  @Override
  public S3Client s3(String region) {
    return require(s3.get(region), "s3 " + region);
  }

  @Override
  public S3ControlClient s3Control() {
    return require(s3Control, "s3control");
  }

  @Override
  public BudgetsClient budgets() {
    return require(budgets, "budgets");
  }

  @Override
  public CloudWatchClient cloudWatch(String region) {
    return require(cloudWatch.get(region), "cloudwatch " + region);
  }

  @Override
  public FreeTierClient freeTier() {
    return require(freeTier, "freetier");
  }

  @Override
  public ElasticLoadBalancingClient elb(String region) {
    return require(elb.get(region), "elb " + region);
  }

  @Override
  public ElasticLoadBalancingV2Client elbV2(String region) {
    return require(elbV2.get(region), "elbv2 " + region);
  }

  @Override
  public RdsClient rds(String region) {
    return require(rds.get(region), "rds " + region);
  }

  @Override
  public EksClient eks(String region) {
    return require(eks.get(region), "eks " + region);
  }

  @Override
  public SageMakerClient sageMaker(String region) {
    return require(sageMaker.get(region), "sagemaker " + region);
  }

  @Override
  public OpenSearchClient openSearch(String region) {
    return require(openSearch.get(region), "opensearch " + region);
  }

  @Override
  public OpenSearchServerlessClient openSearchServerless(String region) {
    return require(openSearchServerless.get(region), "aoss " + region);
  }

  @Override
  public ElastiCacheClient elastiCache(String region) {
    return require(elastiCache.get(region), "elasticache " + region);
  }

  @Override
  public CloudWatchLogsClient logs(String region) {
    return require(logs.get(region), "logs " + region);
  }

  @Override
  public void close() {
    closed = true;
  }

  private static <T> T require(T client, String what) {
    if (client == null) {
      throw new IllegalStateException("no stub for " + what);
    }
    return client;
  }

  /** An AWS service error as the SDK would raise it. */
  public static AwsServiceException error(int status, String code) {
    return AwsServiceException.builder()
        .statusCode(status)
        .awsErrorDetails(
            AwsErrorDetails.builder()
                .errorCode(code)
                .errorMessage(
                    "User: arn:aws:sts::111122223333:assumed-role/x is not authorized (fixture)")
                .build())
        .build();
  }
}
