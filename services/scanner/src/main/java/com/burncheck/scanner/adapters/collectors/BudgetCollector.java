package com.burncheck.scanner.adapters.collectors;

import com.burncheck.scanner.adapters.aws.AwsClients;
import com.burncheck.scanner.domain.inventory.Budget;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.ResourceKind;
import java.util.List;

/** budgets:ViewBudget (DescribeBudgets), every page. */
public final class BudgetCollector implements Collector<Budget> {

  @Override
  public ResourceKind<Budget> kind() {
    return Kinds.BUDGETS;
  }

  @Override
  public List<Budget> collect(AwsClients clients, String region) {
    return clients
        .budgets()
        .describeBudgetsPaginator(r -> r.accountId(clients.accountId()))
        .budgets()
        .stream()
        .map(b -> new Budget(b.budgetName()))
        .toList();
  }
}
