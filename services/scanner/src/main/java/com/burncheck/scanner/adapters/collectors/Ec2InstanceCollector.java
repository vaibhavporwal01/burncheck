package com.burncheck.scanner.adapters.collectors;

import com.burncheck.common.security.UntrustedText;
import com.burncheck.scanner.adapters.aws.AwsClients;
import com.burncheck.scanner.domain.inventory.Ec2Instance;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.ResourceKind;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import software.amazon.awssdk.services.ec2.model.GroupIdentifier;
import software.amazon.awssdk.services.ec2.model.Instance;
import software.amazon.awssdk.services.ec2.model.Tag;

/** ec2:DescribeInstances in one region, every page. */
public final class Ec2InstanceCollector implements Collector<Ec2Instance> {

  @Override
  public ResourceKind<Ec2Instance> kind() {
    return Kinds.EC2_INSTANCES;
  }

  @Override
  public List<Ec2Instance> collect(AwsClients clients, String region) {
    List<Ec2Instance> instances = new ArrayList<>();
    clients
        .ec2(region)
        .describeInstancesPaginator(r -> r.maxResults(1000))
        .reservations()
        .forEach(reservation ->
            reservation.instances().forEach(i -> instances.add(toDomain(region, i))));
    return instances;
  }

  private static Ec2Instance toDomain(String region, Instance instance) {
    String name =
        instance.tags().stream()
            .filter(tag -> "Name".equals(tag.key()))
            .map(Tag::value)
            .findFirst()
            .orElse(instance.instanceId());
    return new Ec2Instance(
        region,
        instance.instanceId(),
        UntrustedText.of(name),
        instance.instanceTypeAsString(),
        instance.state() == null ? "unknown" : instance.state().nameAsString(),
        Optional.ofNullable(instance.launchTime()),
        instance.securityGroups().stream().map(GroupIdentifier::groupId).toList());
  }
}
