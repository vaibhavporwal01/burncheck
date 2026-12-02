package com.burncheck.scanner.adapters.aws;

import java.time.Duration;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import software.amazon.awssdk.auth.credentials.AwsSessionCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.awscore.client.builder.AwsClientBuilder;
import software.amazon.awssdk.awscore.client.builder.AwsSyncClientBuilder;
import software.amazon.awssdk.core.SdkClient;
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration;
import software.amazon.awssdk.core.retry.RetryMode;
import software.amazon.awssdk.http.SdkHttpClient;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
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
 * Real clients for one session: one per service and region, built on first use and reused for every
 * later call in the scan. They share one HTTP client and use the adaptive retry mode: exponential
 * backoff on throttling plus client-side rate limiting, so one busy account backs off instead of
 * failing (SPEC "Engine behaviour").
 */
public final class SessionClients implements AwsClients {

  static final ClientOverrideConfiguration CONFIG =
      ClientOverrideConfiguration.builder()
          .retryStrategy(RetryMode.ADAPTIVE_V2)
          .apiCallTimeout(Duration.ofSeconds(60))
          .build();

  /** Budgets, Free Tier and S3 Control are account-wide; their endpoints live in us-east-1. */
  private static final Region ACCOUNT_WIDE = Region.US_EAST_1;

  private final StaticCredentialsProvider credentials;
  private final String accountId;
  private final SdkHttpClient http;
  private final Map<String, SdkClient> clients = new ConcurrentHashMap<>();

  public SessionClients(AwsSessionCredentials session, String accountId) {
    this(
        session,
        accountId,
        UrlConnectionHttpClient.builder()
            .connectionTimeout(Duration.ofSeconds(5))
            .socketTimeout(Duration.ofSeconds(30))
            .build());
  }

  /** Well-formed dummy credentials for priming; valid nowhere. */
  static final AwsSessionCredentials PRIMING_CREDENTIALS =
      AwsSessionCredentials.create("ASIAPRIMING000000000", "priming-not-a-secret", "priming");

  /**
   * Clients for SnapStart priming only: fixed dummy credentials and the in-memory {@link
   * PrimingHttpClient}, so priming can never reach a real account or the network.
   */
  public static SessionClients forPriming(PrimingHttpClient http) {
    return new SessionClients(PRIMING_CREDENTIALS, "000000000000", http);
  }

  /** Tests pass their own HTTP client to see every request and the close. */
  SessionClients(AwsSessionCredentials session, String accountId, SdkHttpClient http) {
    this.credentials = StaticCredentialsProvider.create(session);
    this.accountId = Objects.requireNonNull(accountId);
    this.http = Objects.requireNonNull(http);
  }

  @Override
  public String accountId() {
    return accountId;
  }

  @Override
  public Ec2Client ec2(String region) {
    return client("ec2", Region.of(region), Ec2Client::builder);
  }

  @Override
  public IamClient iam() {
    return client("iam", Region.AWS_GLOBAL, IamClient::builder);
  }

  @Override
  public CloudTrailClient cloudTrail(String region) {
    return client("cloudtrail", Region.of(region), CloudTrailClient::builder);
  }

  @Override
  public S3Client s3(String region) {
    return client("s3", Region.of(region), S3Client::builder);
  }

  @Override
  public S3ControlClient s3Control() {
    return client("s3control", ACCOUNT_WIDE, S3ControlClient::builder);
  }

  @Override
  public BudgetsClient budgets() {
    return client("budgets", ACCOUNT_WIDE, BudgetsClient::builder);
  }

  @Override
  public CloudWatchClient cloudWatch(String region) {
    return client("cloudwatch", Region.of(region), CloudWatchClient::builder);
  }

  @Override
  public FreeTierClient freeTier() {
    return client("freetier", ACCOUNT_WIDE, FreeTierClient::builder);
  }

  @Override
  public ElasticLoadBalancingClient elb(String region) {
    return client("elb", Region.of(region), ElasticLoadBalancingClient::builder);
  }

  @Override
  public ElasticLoadBalancingV2Client elbV2(String region) {
    return client("elbv2", Region.of(region), ElasticLoadBalancingV2Client::builder);
  }

  @Override
  public RdsClient rds(String region) {
    return client("rds", Region.of(region), RdsClient::builder);
  }

  @Override
  public EksClient eks(String region) {
    return client("eks", Region.of(region), EksClient::builder);
  }

  @Override
  public SageMakerClient sageMaker(String region) {
    return client("sagemaker", Region.of(region), SageMakerClient::builder);
  }

  @Override
  public OpenSearchClient openSearch(String region) {
    return client("opensearch", Region.of(region), OpenSearchClient::builder);
  }

  @Override
  public OpenSearchServerlessClient openSearchServerless(String region) {
    return client("aoss", Region.of(region), OpenSearchServerlessClient::builder);
  }

  @Override
  public ElastiCacheClient elastiCache(String region) {
    return client("elasticache", Region.of(region), ElastiCacheClient::builder);
  }

  @Override
  public CloudWatchLogsClient logs(String region) {
    return client("logs", Region.of(region), CloudWatchLogsClient::builder);
  }

  @SuppressWarnings("unchecked")
  private <B extends AwsClientBuilder<B, C> & AwsSyncClientBuilder<B, C>, C extends SdkClient>
      C client(String service, Region region, Supplier<B> builder) {
    return (C)
        clients.computeIfAbsent(
            service + "|" + region.id(),
            k ->
                builder
                    .get()
                    .httpClient(http)
                    .region(region)
                    .credentialsProvider(credentials)
                    .overrideConfiguration(CONFIG)
                    .build());
  }

  @Override
  public void close() {
    clients.values().forEach(SdkClient::close);
    clients.clear();
    http.close();
  }
}
