package com.burncheck.scanner.domain;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * One scan-queue message: which user's link to scan, under which scan id. Validated before anything
 * else runs.
 */
public record ScanRequest(String uid, String linkId, String scanId) {

  /** Firebase uids are 28 alphanumerics; this also admits the fixed dev test uid. */
  private static final Pattern UID = Pattern.compile("^[A-Za-z0-9_-]{1,128}$");

  private static final Pattern UUID =
      Pattern.compile("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$");

  public ScanRequest {
    Objects.requireNonNull(uid, "uid");
    Objects.requireNonNull(linkId, "linkId");
    Objects.requireNonNull(scanId, "scanId");
    if (!UID.matcher(uid).matches()) {
      throw new IllegalArgumentException("uid has an invalid format");
    }
    if (!UUID.matcher(linkId).matches()) {
      throw new IllegalArgumentException("linkId is not a lowercase UUID");
    }
    if (!UUID.matcher(scanId).matches()) {
      throw new IllegalArgumentException("scanId is not a lowercase UUID");
    }
  }
}
