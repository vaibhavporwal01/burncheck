package com.burncheck.scanner.domain.checks;

import com.burncheck.common.checks.CheckDefinition;
import com.burncheck.common.checks.CheckRegistry;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.inventory.Inventory;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.SageMakerNotebook;
import com.burncheck.scanner.domain.pricing.Estimates;
import com.burncheck.scanner.domain.pricing.PriceTable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A SageMaker notebook instance that is running. */
public final class SageMakerNotebookCheck implements Check {

  @Override
  public CheckDefinition definition() {
    return CheckRegistry.SAGEMAKER_NOTEBOOK;
  }

  @Override
  public List<Finding> evaluate(Inventory inventory) {
    return evaluate(inventory, PriceTable.EMPTY);
  }

  @Override
  public List<Finding> evaluate(Inventory inventory, PriceTable prices) {
    return inventory.all(Kinds.SAGEMAKER_NOTEBOOKS).stream()
        .filter(notebook -> "InService".equals(notebook.status()))
        .map(notebook ->
            finding(inventory, notebook)
                .withMonthlyCost(Estimates.sageMakerNotebook(prices, notebook)))
        .toList();
  }

  private Finding finding(Inventory inventory, SageMakerNotebook notebook) {
    Map<String, String> evidence = new LinkedHashMap<>();
    evidence.put("status", notebook.status());
    evidence.put("instanceType", notebook.instanceType());
    return Findings.of(definition(), notebook.arn(), notebook.region(), notebook.name(), evidence);
  }
}
