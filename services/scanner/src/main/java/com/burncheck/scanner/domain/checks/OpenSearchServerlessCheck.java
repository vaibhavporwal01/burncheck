package com.burncheck.scanner.domain.checks;

import com.burncheck.common.checks.CheckDefinition;
import com.burncheck.common.checks.CheckRegistry;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.inventory.Inventory;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.OpenSearchCollection;
import com.burncheck.scanner.domain.pricing.Estimates;
import com.burncheck.scanner.domain.pricing.PriceTable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** An active OpenSearch Serverless collection: it bills a minimum of compute units every hour. */
public final class OpenSearchServerlessCheck implements Check {

  @Override
  public CheckDefinition definition() {
    return CheckRegistry.OPENSEARCH_SERVERLESS;
  }

  @Override
  public List<Finding> evaluate(Inventory inventory) {
    return evaluate(inventory, PriceTable.EMPTY);
  }

  @Override
  public List<Finding> evaluate(Inventory inventory, PriceTable prices) {
    return inventory.all(Kinds.OPENSEARCH_COLLECTIONS).stream()
        .filter(collection -> "ACTIVE".equals(collection.status()))
        .map(collection ->
            finding(inventory, collection)
                .withMonthlyCost(Estimates.openSearchCollection(prices, collection)))
        .toList();
  }

  private Finding finding(Inventory inventory, OpenSearchCollection collection) {
    Map<String, String> evidence = new LinkedHashMap<>();
    evidence.put("status", collection.status());
    return Findings.of(
        definition(), collection.arn(), collection.region(), collection.name(), evidence);
  }
}
