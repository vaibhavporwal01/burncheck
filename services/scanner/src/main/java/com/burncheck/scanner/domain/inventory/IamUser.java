package com.burncheck.scanner.domain.inventory;

import com.burncheck.common.security.UntrustedText;
import java.util.List;

/**
 * An IAM user, from iam:ListUsers plus ListMFADevices, ListAccessKeys and ListAttachedUserPolicies.
 *
 * @param userName the raw name, used in resource keys
 * @param name the same name as untrusted display text
 */
public record IamUser(
    String arn,
    String userName,
    UntrustedText name,
    boolean hasMfaDevice,
    List<AccessKey> accessKeys,
    List<String> attachedPolicyNames) {
  public IamUser {
    accessKeys = List.copyOf(accessKeys);
    attachedPolicyNames = List.copyOf(attachedPolicyNames);
  }
}
