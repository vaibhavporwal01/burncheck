package com.burncheck.scanner.adapters.aws;

import java.util.HashMap;
import java.util.Map;
import software.amazon.awssdk.awscore.exception.AwsErrorDetails;
import software.amazon.awssdk.awscore.exception.AwsServiceException;
import software.amazon.awssdk.services.cloudtrail.CloudTrailClient;
import software.amazon.awssdk.services.ec2.Ec2Client;
import software.amazon.awssdk.services.iam.IamClient;

/** Hands collectors stub SDK clients that return fixture responses. */
public final class StubClients implements AwsClients {

  public final Map<String, Ec2Client> ec2 = new HashMap<>();
  public final Map<String, CloudTrailClient> cloudTrail = new HashMap<>();
  public IamClient iam;
  public boolean closed;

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
