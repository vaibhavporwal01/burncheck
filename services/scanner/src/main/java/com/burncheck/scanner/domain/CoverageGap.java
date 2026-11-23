package com.burncheck.scanner.domain;

import java.util.Objects;

/**
 * A part of the account the scan could not read. The scan still completes (as PARTIAL) and the
 * report shows what is missing (SPEC "Engine behaviour").
 *
 * @param region an AWS region, or {@link #GLOBAL} for account-wide services such as IAM
 * @param service short service name, e.g. "ec2"
 */
public record CoverageGap(String region, String service, Reason reason) {

  public static final String GLOBAL = "global";

  public enum Reason {
    ACCESS_DENIED,
    THROTTLED,
    TIMEOUT,
    ERROR
  }

  public CoverageGap {
    Objects.requireNonNull(region);
    Objects.requireNonNull(service);
    Objects.requireNonNull(reason);
  }

  /** {@code <region>|<service>|<reason>}, as stored on the scan. */
  public String encode() {
    return region + "|" + service + "|" + reason;
  }
}
