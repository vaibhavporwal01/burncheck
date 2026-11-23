package com.burncheck.scanner.adapters.aws;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import software.amazon.awssdk.auth.credentials.AwsSessionCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.SdkClient;
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration;
import software.amazon.awssdk.core.retry.RetryMode;
import software.amazon.awssdk.http.SdkHttpClient;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.cloudtrail.CloudTrailClient;
import software.amazon.awssdk.services.ec2.Ec2Client;
import software.amazon.awssdk.services.iam.IamClient;

/**
 * Real clients for one session. They share one HTTP client and use the adaptive retry mode:
 * exponential backoff on throttling plus client-side rate limiting, so one busy account backs off
 * instead of failing (SPEC "Engine behaviour").
 */
public final class SessionClients implements AwsClients {

  static final ClientOverrideConfiguration CONFIG =
      ClientOverrideConfiguration.builder()
          .retryStrategy(RetryMode.ADAPTIVE_V2)
          .apiCallTimeout(Duration.ofSeconds(60))
          .build();

  private final StaticCredentialsProvider credentials;
  private final SdkHttpClient http =
      UrlConnectionHttpClient.builder()
          .connectionTimeout(Duration.ofSeconds(5))
          .socketTimeout(Duration.ofSeconds(30))
          .build();
  private final Map<String, SdkClient> clients = new ConcurrentHashMap<>();

  public SessionClients(AwsSessionCredentials session) {
    this.credentials = StaticCredentialsProvider.create(session);
  }

  @Override
  public Ec2Client ec2(String region) {
    return (Ec2Client)
        clients.computeIfAbsent(
            "ec2|" + region,
            k ->
                Ec2Client.builder()
                    .httpClient(http)
                    .region(Region.of(region))
                    .credentialsProvider(credentials)
                    .overrideConfiguration(CONFIG)
                    .build());
  }

  @Override
  public IamClient iam() {
    return (IamClient)
        clients.computeIfAbsent(
            "iam",
            k ->
                IamClient.builder()
                    .httpClient(http)
                    .region(Region.AWS_GLOBAL)
                    .credentialsProvider(credentials)
                    .overrideConfiguration(CONFIG)
                    .build());
  }

  @Override
  public CloudTrailClient cloudTrail(String region) {
    return (CloudTrailClient)
        clients.computeIfAbsent(
            "cloudtrail|" + region,
            k ->
                CloudTrailClient.builder()
                    .httpClient(http)
                    .region(Region.of(region))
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
