package com.burncheck.scanner.domain.checks;

import com.burncheck.common.checks.CheckDefinition;
import com.burncheck.common.checks.CheckRegistry;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.inventory.Ec2Instance;
import com.burncheck.scanner.domain.inventory.Inventory;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.pricing.Estimates;
import com.burncheck.scanner.domain.pricing.PriceTable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Every running EC2 instance, in every region read. Each one burns credits while it runs. */
public final class Ec2RunningCheck implements Check {

  static final String RUNNING = "running";

  @Override
  public CheckDefinition definition() {
    return CheckRegistry.EC2_RUNNING;
  }

  @Override
  public List<Finding> evaluate(Inventory inventory) {
    return evaluate(inventory, PriceTable.EMPTY);
  }

  @Override
  public List<Finding> evaluate(Inventory inventory, PriceTable prices) {
    return inventory.all(Kinds.EC2_INSTANCES).stream()
        .filter(instance -> RUNNING.equals(instance.state()))
        .map(instance ->
            finding(inventory.accountId(), instance)
                .withMonthlyCost(Estimates.ec2(prices, instance)))
        .toList();
  }

  private Finding finding(String accountId, Ec2Instance instance) {
    Map<String, String> evidence = new LinkedHashMap<>();
    evidence.put("instanceId", instance.instanceId());
    evidence.put("instanceType", instance.instanceType());
    evidence.put("state", instance.state());
    instance.launchTime().ifPresent(at -> evidence.put("launchTime", at.toString()));
    return Findings.of(
        definition(),
        "arn:aws:ec2:" + instance.region() + ":" + accountId + ":instance/" + instance.instanceId(),
        instance.region(),
        instance.name(),
        evidence);
  }
}
