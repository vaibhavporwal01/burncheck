package com.burncheck.scanner.domain.inventory;

import java.time.Instant;
import java.util.Optional;

/**
 * One access key of an IAM user. The key id is not a secret, but it is shown only by its last four
 * characters.
 *
 * @param status "Active" or "Inactive"
 */
public record AccessKey(String keyId, String status, Optional<Instant> created) {

  public boolean active() {
    return "Active".equals(status);
  }

  /** The last four characters, as the IAM console shows them. */
  public String last4() {
    return keyId.length() <= 4 ? keyId : keyId.substring(keyId.length() - 4);
  }
}
