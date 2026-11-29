package com.burncheck.scanner.adapters.collectors;

import com.burncheck.common.security.UntrustedText;
import com.burncheck.scanner.adapters.aws.AwsClients;
import com.burncheck.scanner.domain.inventory.ElasticIp;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.ResourceKind;
import java.util.List;
import java.util.Optional;

/** ec2:DescribeAddresses in one region (not paginated by the API). */
public final class ElasticIpCollector implements Collector<ElasticIp> {

  @Override
  public ResourceKind<ElasticIp> kind() {
    return Kinds.ELASTIC_IPS;
  }

  @Override
  public List<ElasticIp> collect(AwsClients clients, String region) {
    return clients.ec2(region).describeAddresses(r -> {}).addresses().stream()
        .map(a -> {
          String id = a.allocationId() == null ? a.publicIp() : a.allocationId();
          return new ElasticIp(
              region,
              id,
              a.publicIp(),
              UntrustedText.of(Ec2Tags.name(a.tags(), a.publicIp())),
              Optional.ofNullable(a.associationId()));
        })
        .toList();
  }
}
