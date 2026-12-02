package com.burncheck.scanner.domain.checks;

import com.burncheck.common.checks.CheckDefinition;
import com.burncheck.common.checks.CheckRegistry;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.inventory.ElasticIp;
import com.burncheck.scanner.domain.inventory.Inventory;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.pricing.Estimates;
import com.burncheck.scanner.domain.pricing.PriceTable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** An Elastic IP attached to nothing. Every public IPv4 address bills by the hour. */
public final class PublicIpIdleCheck implements Check {

  @Override
  public CheckDefinition definition() {
    return CheckRegistry.PUBLIC_IP_IDLE;
  }

  @Override
  public List<Finding> evaluate(Inventory inventory) {
    return evaluate(inventory, PriceTable.EMPTY);
  }

  @Override
  public List<Finding> evaluate(Inventory inventory, PriceTable prices) {
    return inventory.all(Kinds.ELASTIC_IPS).stream()
        .filter(ip -> ip.associationId().isEmpty())
        .map(ip -> finding(inventory, ip).withMonthlyCost(Estimates.idleIp(prices, ip)))
        .toList();
  }

  private Finding finding(Inventory inventory, ElasticIp ip) {
    Map<String, String> evidence = new LinkedHashMap<>();
    evidence.put("publicIp", ip.publicIp());
    evidence.put("allocationId", ip.allocationId());
    return Findings.of(
        definition(),
        "arn:aws:ec2:"
            + ip.region()
            + ":"
            + inventory.accountId()
            + ":elastic-ip/"
            + ip.allocationId(),
        ip.region(),
        ip.name(),
        evidence);
  }
}
