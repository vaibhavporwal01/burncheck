package com.burncheck.scanner.adapters.collectors;

import com.burncheck.common.security.UntrustedText;
import com.burncheck.scanner.adapters.aws.AwsClients;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.NatGateway;
import com.burncheck.scanner.domain.inventory.ResourceKind;
import java.util.List;

/** ec2:DescribeNatGateways in one region. */
public final class NatGatewayCollector implements Collector<NatGateway> {

  @Override
  public ResourceKind<NatGateway> kind() {
    return Kinds.NAT_GATEWAYS;
  }

  @Override
  public List<NatGateway> collect(AwsClients clients, String region) {
    return clients
        .ec2(region)
        .describeNatGatewaysPaginator(r -> r.maxResults(1000))
        .natGateways()
        .stream()
        .map(n ->
            new NatGateway(
                region,
                n.natGatewayId(),
                UntrustedText.of(Ec2Tags.name(n.tags(), n.natGatewayId())),
                n.stateAsString()))
        .toList();
  }
}
