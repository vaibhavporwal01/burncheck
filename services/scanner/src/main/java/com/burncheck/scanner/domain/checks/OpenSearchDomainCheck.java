package com.burncheck.scanner.domain.checks;

import com.burncheck.common.checks.CheckDefinition;
import com.burncheck.common.checks.CheckRegistry;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.inventory.Inventory;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.OpenSearchDomain;
import com.burncheck.scanner.domain.pricing.Estimates;
import com.burncheck.scanner.domain.pricing.PriceTable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Every OpenSearch Service domain. Only counted: size and nodes are not read (coverage note
 * eks-opensearch-count-only).
 */
public final class OpenSearchDomainCheck implements Check {

  @Override
  public CheckDefinition definition() {
    return CheckRegistry.OPENSEARCH_DOMAIN;
  }

  @Override
  public List<Finding> evaluate(Inventory inventory) {
    return evaluate(inventory, PriceTable.EMPTY);
  }

  @Override
  public List<Finding> evaluate(Inventory inventory, PriceTable prices) {
    return inventory.all(Kinds.OPENSEARCH_DOMAINS).stream()
        .filter(domain -> true)
        .map(domain ->
            finding(inventory, domain).withMonthlyCost(Estimates.openSearchDomain(prices, domain)))
        .toList();
  }

  private Finding finding(Inventory inventory, OpenSearchDomain domain) {
    Map<String, String> evidence = new LinkedHashMap<>();
    evidence.put("engineType", domain.engineType());
    return Findings.of(
        definition(),
        "arn:aws:es:"
            + domain.region()
            + ":"
            + inventory.accountId()
            + ":domain/"
            + domain.domainName(),
        domain.region(),
        domain.name(),
        evidence);
  }
}
