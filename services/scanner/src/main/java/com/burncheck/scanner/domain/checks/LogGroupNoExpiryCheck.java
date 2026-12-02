package com.burncheck.scanner.domain.checks;

import com.burncheck.common.checks.CheckDefinition;
import com.burncheck.common.checks.CheckRegistry;
import com.burncheck.common.security.UntrustedText;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.inventory.Inventory;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.LogGroup;
import com.burncheck.scanner.domain.pricing.Estimates;
import com.burncheck.scanner.domain.pricing.PriceTable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Log groups that keep events forever, as one finding per region rather than per group: Lambda and
 * other services create many groups, and a list of hundreds would bury everything else (DECISIONS
 * #58). Evidence has the count and stored bytes. Group names are set by whoever controls the
 * account, so they are never evidence.
 */
public final class LogGroupNoExpiryCheck implements Check {

  @Override
  public CheckDefinition definition() {
    return CheckRegistry.LOG_GROUP_NO_EXPIRY;
  }

  @Override
  public List<Finding> evaluate(Inventory inventory) {
    return evaluate(inventory, PriceTable.EMPTY);
  }

  @Override
  public List<Finding> evaluate(Inventory inventory, PriceTable prices) {
    Map<String, List<LogGroup>> byRegion =
        inventory.all(Kinds.LOG_GROUPS).stream()
            .filter(g -> g.retentionDays().isEmpty())
            .collect(Collectors.groupingBy(LogGroup::region, TreeMap::new, Collectors.toList()));
    return byRegion.entrySet().stream()
        .map(e ->
            finding(e.getKey(), e.getValue())
                .withMonthlyCost(Estimates.logGroups(prices, e.getKey(), e.getValue())))
        .toList();
  }

  private Finding finding(String region, List<LogGroup> groups) {
    Map<String, String> evidence = new LinkedHashMap<>();
    evidence.put("count", Integer.toString(groups.size()));
    evidence.put(
        "storedBytes", Long.toString(groups.stream().mapToLong(LogGroup::storedBytes).sum()));
    evidence.put(
        "largestStoredBytes",
        Long.toString(groups.stream().mapToLong(LogGroup::storedBytes).max().orElse(0)));
    return Findings.of(
        definition(),
        region + "|logs|no-expiry",
        region,
        UntrustedText.of(groups.size() + " log groups"),
        evidence);
  }
}
