package com.burncheck.scanner.domain.checks;

import com.burncheck.common.checks.CheckDefinition;
import com.burncheck.common.checks.CheckRegistry;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.inventory.Inventory;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.SageMakerEndpoint;
import com.burncheck.scanner.domain.pricing.Estimates;
import com.burncheck.scanner.domain.pricing.PriceTable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A SageMaker endpoint in service: its instances bill by the hour with or without traffic. */
public final class SageMakerEndpointCheck implements Check {

  @Override
  public CheckDefinition definition() {
    return CheckRegistry.SAGEMAKER_ENDPOINT;
  }

  @Override
  public List<Finding> evaluate(Inventory inventory) {
    return evaluate(inventory, PriceTable.EMPTY);
  }

  @Override
  public List<Finding> evaluate(Inventory inventory, PriceTable prices) {
    return inventory.all(Kinds.SAGEMAKER_ENDPOINTS).stream()
        .filter(endpoint -> "InService".equals(endpoint.status()))
        .map(endpoint ->
            finding(inventory, endpoint)
                .withMonthlyCost(Estimates.sageMakerEndpoint(prices, endpoint)))
        .toList();
  }

  private Finding finding(Inventory inventory, SageMakerEndpoint endpoint) {
    Map<String, String> evidence = new LinkedHashMap<>();
    evidence.put("status", endpoint.status());
    endpoint.instanceCount().ifPresent(n -> evidence.put("instances", Integer.toString(n)));
    return Findings.of(definition(), endpoint.arn(), endpoint.region(), endpoint.name(), evidence);
  }
}
