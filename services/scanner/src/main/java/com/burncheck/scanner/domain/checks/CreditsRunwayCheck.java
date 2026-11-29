package com.burncheck.scanner.domain.checks;

import com.burncheck.common.checks.CheckDefinition;
import com.burncheck.common.checks.CheckRegistry;
import com.burncheck.common.domain.Severity;
import com.burncheck.common.security.UntrustedText;
import com.burncheck.scanner.domain.CoverageGap;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.inventory.AccountPlan;
import com.burncheck.scanner.domain.inventory.Inventory;
import com.burncheck.scanner.domain.inventory.Kinds;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The Free plan ends soon: HIGH when it has expired or ends within {@link #RED} days, MEDIUM within
 * {@link #AMBER} days. These match SPEC's runway card (amber at 14 days, red at 7). The projected
 * run-out date from the burn rate comes with pricing (prompt 10). Paid-plan accounts are not
 * checked: their promotional credits are not readable (coverage note promo-credits-not-checked).
 */
public final class CreditsRunwayCheck implements Check {

  static final Duration AMBER = Duration.ofDays(14);
  static final Duration RED = Duration.ofDays(7);
  static final String EXPIRED = "EXPIRED";

  @Override
  public CheckDefinition definition() {
    return CheckRegistry.CREDITS_RUNWAY;
  }

  @Override
  public List<Finding> evaluate(Inventory inventory) {
    return inventory.all(Kinds.ACCOUNT_PLAN).stream()
        .filter(AccountPlan::free)
        .map(plan -> finding(inventory, plan))
        .flatMap(Optional::stream)
        .toList();
  }

  private Optional<Finding> finding(Inventory inventory, AccountPlan plan) {
    Instant now = inventory.readAt();
    boolean expired = plan.status().map(EXPIRED::equals).orElse(false);
    Optional<Duration> left = plan.expiresAt().map(at -> Duration.between(now, at));
    Severity severity;
    if (expired || left.map(d -> d.compareTo(RED) <= 0).orElse(false)) {
      severity = Severity.HIGH;
    } else if (left.map(d -> d.compareTo(AMBER) <= 0).orElse(false)) {
      severity = Severity.MEDIUM;
    } else {
      return Optional.empty();
    }
    Map<String, String> evidence = new LinkedHashMap<>();
    evidence.put("plan", plan.type());
    plan.status().ifPresent(s -> evidence.put("status", s));
    plan.expiresAt().ifPresent(at -> evidence.put("expiresAt", at.toString()));
    left.ifPresent(d -> evidence.put("daysLeft", Long.toString(Math.max(0, d.toDays()))));
    plan.remainingCreditsCents()
        .ifPresent(c -> evidence.put("remainingCreditsCents", Long.toString(c)));
    return Optional.of(
        Findings.of(
            definition(),
            severity,
            "account:" + inventory.accountId() + "|free-plan",
            CoverageGap.GLOBAL,
            UntrustedText.of("Free plan"),
            evidence));
  }
}
