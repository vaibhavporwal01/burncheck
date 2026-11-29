package com.burncheck.scanner.domain.inventory;

import com.burncheck.common.security.UntrustedText;
import java.util.List;

/** An EC2 security group with its inbound rules (ec2:DescribeSecurityGroups). */
public record SecurityGroup(
    String region, String groupId, UntrustedText name, List<IngressRule> ingress) {
  public SecurityGroup {
    ingress = List.copyOf(ingress);
  }

  /**
   * One inbound rule.
   *
   * @param protocol "tcp", "udp", "icmp", or "-1" for all traffic
   * @param fromPort first port, or -1 when the rule has no ports (all traffic)
   * @param toPort last port, or -1
   * @param sources IPv4 and IPv6 CIDRs the rule allows
   */
  public record IngressRule(String protocol, int fromPort, int toPort, List<String> sources) {
    public IngressRule {
      sources = List.copyOf(sources);
    }
  }
}
