package com.burncheck.scanner.domain;

import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A link that is ready to scan. Built only from a stored link, never from a queue message, so a
 * message cannot point the scanner at a role of its choosing.
 *
 * <p>{@link #toString()} leaves out the account id and role ARN (CLAUDE.md security rule 4).
 */
public record ScanTarget(
    String uid, String linkId, String accountId, String roleArn, ExternalId externalId) {

  private static final Pattern ACCOUNT_ID = Pattern.compile("^\\d{12}$");

  /** Only roles our template creates; the scanner role's IAM policy enforces the same pattern. */
  private static final Pattern ROLE_ARN =
      Pattern.compile("^arn:aws:iam::(\\d{12}):role/BurnCheckReadOnly-[A-Za-z0-9-]{1,40}$");

  /** STS role session names are at most 64 characters. */
  static final int MAX_SESSION_NAME = 64;

  public ScanTarget {
    Objects.requireNonNull(uid, "uid");
    Objects.requireNonNull(linkId, "linkId");
    Objects.requireNonNull(externalId, "externalId");
    if (accountId == null || !ACCOUNT_ID.matcher(accountId).matches()) {
      throw new InvalidLinkException("account id is not 12 digits");
    }
    Matcher arn = ROLE_ARN.matcher(roleArn == null ? "" : roleArn);
    if (!arn.matches()) {
      throw new InvalidLinkException("role ARN is not a BurnCheckReadOnly role");
    }
    if (!arn.group(1).equals(accountId)) {
      throw new InvalidLinkException("role ARN is in a different account than the link");
    }
  }

  /**
   * {@code burncheck-<uid>}, so every scan shows in the student's CloudTrail under their user (SPEC
   * "Sessions"). Cut to 64 characters, the STS limit.
   */
  public String sessionName() {
    String name = "burncheck-" + uid;
    return name.length() <= MAX_SESSION_NAME ? name : name.substring(0, MAX_SESSION_NAME);
  }

  @Override
  public String toString() {
    return "ScanTarget[linkId=" + linkId + "]";
  }
}
