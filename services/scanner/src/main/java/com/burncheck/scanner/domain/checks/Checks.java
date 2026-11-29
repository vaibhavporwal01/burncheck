package com.burncheck.scanner.domain.checks;

import java.util.List;

/** Every check implementation the engine runs, one per active registry entry (ChecksTest). */
public final class Checks {

  public static final List<Check> ALL =
      List.of(
          new RootMfaCheck(),
          new RootAccessKeysCheck(),
          new IamUserMfaCheck(),
          new AccessKeyOldCheck(),
          new KeyQuarantinePolicyCheck(),
          new PortsOpenCheck(),
          new S3PublicCheck(),
          new CloudTrailOffCheck(),
          new BudgetMissingCheck(),
          new BillingAlarmMissingCheck(),
          new CreditsRunwayCheck(),
          new Ec2RunningCheck(),
          new NatGatewayCheck(),
          new PublicIpIdleCheck(),
          new LoadBalancerCheck(),
          new EbsUnattachedCheck(),
          new SnapshotOldCheck(),
          new RdsInstanceCheck(),
          new EksClusterCheck(),
          new SageMakerEndpointCheck(),
          new SageMakerNotebookCheck(),
          new OpenSearchDomainCheck(),
          new OpenSearchServerlessCheck(),
          new ElastiCacheClusterCheck(),
          new LogGroupNoExpiryCheck());

  private Checks() {}
}
