package com.burncheck.scanner.adapters.collectors;

import com.burncheck.common.security.UntrustedText;
import com.burncheck.scanner.adapters.aws.AwsClients;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.ResourceKind;
import com.burncheck.scanner.domain.inventory.SecurityGroup;
import com.burncheck.scanner.domain.inventory.SecurityGroup.IngressRule;
import java.util.ArrayList;
import java.util.List;
import software.amazon.awssdk.services.ec2.model.IpPermission;
import software.amazon.awssdk.services.ec2.model.IpRange;
import software.amazon.awssdk.services.ec2.model.Ipv6Range;

/** ec2:DescribeSecurityGroups in one region, with every inbound rule's CIDR sources. */
public final class SecurityGroupCollector implements Collector<SecurityGroup> {

  @Override
  public ResourceKind<SecurityGroup> kind() {
    return Kinds.SECURITY_GROUPS;
  }

  @Override
  public List<SecurityGroup> collect(AwsClients clients, String region) {
    return clients
        .ec2(region)
        .describeSecurityGroupsPaginator(r -> r.maxResults(1000))
        .securityGroups()
        .stream()
        .map(g ->
            new SecurityGroup(
                region,
                g.groupId(),
                UntrustedText.of(g.groupName()),
                g.ipPermissions().stream().map(SecurityGroupCollector::rule).toList()))
        .toList();
  }

  private static IngressRule rule(IpPermission p) {
    List<String> sources = new ArrayList<>();
    p.ipRanges().stream().map(IpRange::cidrIp).forEach(sources::add);
    p.ipv6Ranges().stream().map(Ipv6Range::cidrIpv6).forEach(sources::add);
    return new IngressRule(
        p.ipProtocol(),
        p.fromPort() == null ? -1 : p.fromPort(),
        p.toPort() == null ? -1 : p.toPort(),
        sources);
  }
}
