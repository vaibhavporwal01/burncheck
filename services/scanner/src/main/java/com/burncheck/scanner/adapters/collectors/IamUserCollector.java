package com.burncheck.scanner.adapters.collectors;

import com.burncheck.common.security.UntrustedText;
import com.burncheck.scanner.adapters.aws.AwsClients;
import com.burncheck.scanner.domain.inventory.AccessKey;
import com.burncheck.scanner.domain.inventory.IamUser;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.ResourceKind;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import software.amazon.awssdk.services.iam.IamClient;
import software.amazon.awssdk.services.iam.model.AttachedPolicy;
import software.amazon.awssdk.services.iam.model.User;

/**
 * iam:ListUsers, then for each user ListMFADevices, ListAccessKeys and ListAttachedUserPolicies.
 * Student accounts have few users, so the per-user calls stay small.
 */
public final class IamUserCollector implements Collector<IamUser> {

  @Override
  public ResourceKind<IamUser> kind() {
    return Kinds.IAM_USERS;
  }

  @Override
  public List<IamUser> collect(AwsClients clients, String region) {
    IamClient iam = clients.iam();
    List<IamUser> users = new ArrayList<>();
    for (User user : iam.listUsersPaginator(r -> r.maxItems(1000)).users()) {
      String name = user.userName();
      boolean mfa =
          iam.listMFADevicesPaginator(r -> r.userName(name)).mfaDevices().iterator().hasNext();
      List<AccessKey> keys =
          iam.listAccessKeysPaginator(r -> r.userName(name)).accessKeyMetadata().stream()
              .map(k ->
                  new AccessKey(
                      k.accessKeyId(), k.statusAsString(), Optional.ofNullable(k.createDate())))
              .toList();
      List<String> policies =
          iam.listAttachedUserPoliciesPaginator(r -> r.userName(name)).attachedPolicies().stream()
              .map(AttachedPolicy::policyName)
              .toList();
      users.add(new IamUser(user.arn(), name, UntrustedText.of(name), mfa, keys, policies));
    }
    return users;
  }
}
