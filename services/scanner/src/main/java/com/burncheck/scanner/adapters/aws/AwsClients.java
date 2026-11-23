package com.burncheck.scanner.adapters.aws;

import software.amazon.awssdk.services.cloudtrail.CloudTrailClient;
import software.amazon.awssdk.services.ec2.Ec2Client;
import software.amazon.awssdk.services.iam.IamClient;

/**
 * SDK clients for one assumed-role session, one per service and region, created on first use.
 * Collectors get their clients here, so tests can hand them stubs.
 */
public interface AwsClients extends AutoCloseable {

  Ec2Client ec2(String region);

  IamClient iam();

  CloudTrailClient cloudTrail(String region);

  @Override
  void close();
}
