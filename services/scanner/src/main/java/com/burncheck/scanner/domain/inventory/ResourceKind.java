package com.burncheck.scanner.domain.inventory;

import java.util.Objects;

/**
 * A kind of thing a collector reads, e.g. EC2 instances. Typed, so checks get back exactly the
 * records a collector put in.
 *
 * @param name unique name, e.g. "ec2.instances"
 * @param service short service name used in coverage gaps, e.g. "ec2"
 * @param global true for account-wide data read once (IAM, CloudTrail), false for per-region data
 */
public record ResourceKind<T>(String name, String service, boolean global, Class<T> type) {

  public ResourceKind {
    Objects.requireNonNull(name);
    Objects.requireNonNull(service);
    Objects.requireNonNull(type);
  }
}
