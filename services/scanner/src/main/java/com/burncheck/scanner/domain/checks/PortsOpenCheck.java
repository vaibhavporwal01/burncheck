package com.burncheck.scanner.domain.checks;

import com.burncheck.common.checks.CheckDefinition;
import com.burncheck.common.checks.CheckRegistry;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.inventory.Ec2Instance;
import com.burncheck.scanner.domain.inventory.Inventory;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.SecurityGroup;
import com.burncheck.scanner.domain.inventory.SecurityGroup.IngressRule;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * A security group lets the whole internet (0.0.0.0/0 or ::/0) reach SSH (22) or RDP (3389),
 * including through an all-traffic or port-range rule. One finding per group, with the instances it
 * is attached to.
 */
public final class PortsOpenCheck implements Check {

  static final List<Integer> ADMIN_PORTS = List.of(22, 3389);
  static final Set<String> ANYWHERE = Set.of("0.0.0.0/0", "::/0");

  @Override
  public CheckDefinition definition() {
    return CheckRegistry.PORTS_OPEN;
  }

  @Override
  public List<Finding> evaluate(Inventory inventory) {
    List<Ec2Instance> instances = inventory.all(Kinds.EC2_INSTANCES);
    return inventory.all(Kinds.SECURITY_GROUPS).stream()
        .map(group -> finding(inventory.accountId(), group, instances))
        .flatMap(Optional::stream)
        .toList();
  }

  private Optional<Finding> finding(
      String accountId, SecurityGroup group, List<Ec2Instance> instances) {
    Set<Integer> open = new TreeSet<>();
    for (IngressRule rule : group.ingress()) {
      if (rule.sources().stream().noneMatch(ANYWHERE::contains)) {
        continue;
      }
      for (int port : ADMIN_PORTS) {
        if (covers(rule, port)) {
          open.add(port);
        }
      }
    }
    if (open.isEmpty()) {
      return Optional.empty();
    }
    long attached =
        instances.stream()
            .filter(i -> i.region().equals(group.region()))
            .filter(i -> i.securityGroupIds().contains(group.groupId()))
            .count();
    Map<String, String> evidence = new LinkedHashMap<>();
    evidence.put("groupId", group.groupId());
    evidence.put("openPorts", String.join(",", open.stream().map(String::valueOf).toList()));
    evidence.put("port", String.valueOf(open.iterator().next()));
    evidence.put("attachedInstances", Long.toString(attached));
    return Optional.of(
        Findings.of(
            definition(),
            "arn:aws:ec2:"
                + group.region()
                + ":"
                + accountId
                + ":security-group/"
                + group.groupId(),
            group.region(),
            group.name(),
            evidence));
  }

  /** All traffic, or a TCP rule whose port range includes {@code port}. */
  static boolean covers(IngressRule rule, int port) {
    if ("-1".equals(rule.protocol())) {
      return true;
    }
    if (!"tcp".equals(rule.protocol()) && !"6".equals(rule.protocol())) {
      return false;
    }
    return rule.fromPort() <= port && port <= rule.toPort();
  }
}
