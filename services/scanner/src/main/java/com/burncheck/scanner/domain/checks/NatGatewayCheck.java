package com.burncheck.scanner.domain.checks;

import com.burncheck.common.checks.CheckDefinition;
import com.burncheck.common.checks.CheckRegistry;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.inventory.Inventory;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.NatGateway;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** A NAT gateway that exists (available or pending) bills every hour. */
public final class NatGatewayCheck implements Check {

  static final Set<String> BILLING_STATES = Set.of("available", "pending");

  @Override
  public CheckDefinition definition() {
    return CheckRegistry.NAT_GATEWAY;
  }

  @Override
  public List<Finding> evaluate(Inventory inventory) {
    return inventory.all(Kinds.NAT_GATEWAYS).stream()
        .filter(nat -> BILLING_STATES.contains(nat.state()))
        .map(nat -> finding(inventory, nat))
        .toList();
  }

  private Finding finding(Inventory inventory, NatGateway nat) {
    Map<String, String> evidence = new LinkedHashMap<>();
    evidence.put("natGatewayId", nat.natGatewayId());
    evidence.put("state", nat.state());
    return Findings.of(
        definition(),
        "arn:aws:ec2:"
            + nat.region()
            + ":"
            + inventory.accountId()
            + ":natgateway/"
            + nat.natGatewayId(),
        nat.region(),
        nat.name(),
        evidence);
  }
}
