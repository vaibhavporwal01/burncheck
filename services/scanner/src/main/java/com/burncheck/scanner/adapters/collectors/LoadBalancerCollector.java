package com.burncheck.scanner.adapters.collectors;

import com.burncheck.common.security.UntrustedText;
import com.burncheck.scanner.adapters.aws.AwsClients;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.LoadBalancer;
import com.burncheck.scanner.domain.inventory.ResourceKind;
import java.util.ArrayList;
import java.util.List;

/**
 * elasticloadbalancing:DescribeLoadBalancers in one region, through both APIs: v2 (application,
 * network, gateway) and classic. One IAM action covers both.
 */
public final class LoadBalancerCollector implements Collector<LoadBalancer> {

  @Override
  public ResourceKind<LoadBalancer> kind() {
    return Kinds.LOAD_BALANCERS;
  }

  @Override
  public List<LoadBalancer> collect(AwsClients clients, String region) {
    List<LoadBalancer> all = new ArrayList<>();
    clients
        .elbV2(region)
        .describeLoadBalancersPaginator(r -> {})
        .loadBalancers()
        .forEach(lb ->
            all.add(
                new LoadBalancer(
                    region,
                    lb.loadBalancerArn(),
                    UntrustedText.of(lb.loadBalancerName()),
                    lb.typeAsString(),
                    lb.state() == null ? "unknown" : lb.state().codeAsString())));
    clients
        .elb(region)
        .describeLoadBalancersPaginator(r -> {})
        .loadBalancerDescriptions()
        .forEach(lb ->
            all.add(
                new LoadBalancer(
                    region,
                    region + "|elb|" + lb.loadBalancerName(),
                    UntrustedText.of(lb.loadBalancerName()),
                    "classic",
                    "active")));
    return all;
  }
}
