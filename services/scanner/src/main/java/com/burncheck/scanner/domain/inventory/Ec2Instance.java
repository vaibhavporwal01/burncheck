package com.burncheck.scanner.domain.inventory;

import com.burncheck.common.security.UntrustedText;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * An EC2 instance.
 *
 * @param name the Name tag, as untrusted display text
 * @param state the instance state name, e.g. "running"
 * @param securityGroupIds the security groups attached to the instance
 */
public record Ec2Instance(
    String region,
    String instanceId,
    UntrustedText name,
    String instanceType,
    String state,
    Optional<Instant> launchTime,
    List<String> securityGroupIds) {
  public Ec2Instance {
    securityGroupIds = List.copyOf(securityGroupIds);
  }
}
