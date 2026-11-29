package com.burncheck.scanner.adapters.collectors;

import com.burncheck.scanner.adapters.aws.AwsClients;
import com.burncheck.scanner.domain.inventory.AccountPublicAccessBlock;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.PublicAccessBlock;
import com.burncheck.scanner.domain.inventory.ResourceKind;
import java.util.List;
import java.util.Optional;
import software.amazon.awssdk.services.s3control.model.PublicAccessBlockConfiguration;
import software.amazon.awssdk.services.s3control.model.S3ControlException;

/** s3:GetAccountPublicAccessBlock through S3 Control. "Not set" is a normal answer. */
public final class AccountPublicAccessBlockCollector
    implements Collector<AccountPublicAccessBlock> {

  @Override
  public ResourceKind<AccountPublicAccessBlock> kind() {
    return Kinds.ACCOUNT_PUBLIC_ACCESS_BLOCK;
  }

  @Override
  public List<AccountPublicAccessBlock> collect(AwsClients clients, String region) {
    try {
      PublicAccessBlockConfiguration c =
          clients
              .s3Control()
              .getPublicAccessBlock(r -> r.accountId(clients.accountId()))
              .publicAccessBlockConfiguration();
      return List.of(
          new AccountPublicAccessBlock(
              Optional.of(
                  new PublicAccessBlock(
                      Boolean.TRUE.equals(c.blockPublicAcls()),
                      Boolean.TRUE.equals(c.ignorePublicAcls()),
                      Boolean.TRUE.equals(c.blockPublicPolicy()),
                      Boolean.TRUE.equals(c.restrictPublicBuckets())))));
    } catch (S3ControlException e) {
      if (e.awsErrorDetails() != null
          && S3BucketCollector.NO_BLOCK.equals(e.awsErrorDetails().errorCode())) {
        return List.of(new AccountPublicAccessBlock(Optional.empty()));
      }
      throw e;
    }
  }
}
