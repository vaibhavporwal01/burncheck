package com.burncheck.scanner.domain.checks;

import com.burncheck.common.checks.CheckDefinition;
import com.burncheck.common.checks.CheckRegistry;
import com.burncheck.common.domain.Severity;
import com.burncheck.common.money.CentsRange;
import com.burncheck.common.money.Runway;
import com.burncheck.common.security.UntrustedText;
import com.burncheck.scanner.domain.CoverageGap;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.inventory.AccountPlan;
import com.burncheck.scanner.domain.inventory.Inventory;
import com.burncheck.scanner.domain.inventory.Kinds;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The Free plan runs out soon: HIGH when it has expired or runs out within {@link
 * Runway#CRITICAL_DAYS} days, MEDIUM within {@link Runway#WARNING_DAYS}. "Runs out" is the earlier
 * of the plan's end date and its credits being used up at the scan's burn (the high end when the
 * burn is a range), matching SPEC's runway card (amber at 14 days, red at 7). Paid-plan accounts
 * are not checked: their promotional credits are not readable (coverage note
 * promo-credits-not-checked).
 */
public final class CreditsRunwayCheck implements RunwayCheck {

  static final String EXPIRED = "EXPIRED";

  @Override
  public CheckDefinition definition() {
    return CheckRegistry.CREDITS_RUNWAY;
  }

  /** Without prices: the runway from the plan's end date alone. */
  @Override
  public List<Finding> evaluate(Inventory inventory) {
    return evaluate(inventory, ScanEvaluation.runway(inventory, CentsRange.ZERO));
  }

  @Override
  public List<Finding> evaluate(Inventory inventory, Runway runway) {
    return inventory.all(Kinds.ACCOUNT_PLAN).stream()
        .filter(AccountPlan::free)
        .map(plan -> finding(inventory, plan, runway))
        .flatMap(Optional::stream)
        .toList();
  }

  private Optional<Finding> finding(Inventory inventory, AccountPlan plan, Runway runway) {
    boolean expired = plan.status().map(EXPIRED::equals).orElse(false);
    Severity severity;
    if (expired || runway.status() == Runway.Status.CRITICAL) {
      severity = Severity.HIGH;
    } else if (runway.status() == Runway.Status.WARNING) {
      severity = Severity.MEDIUM;
    } else {
      return Optional.empty();
    }
    Map<String, String> evidence = new LinkedHashMap<>();
    evidence.put("plan", plan.type());
    plan.status().ifPresent(s -> evidence.put("status", s));
    plan.expiresAt().ifPresent(at -> evidence.put("expiresAt", at.toString()));
    plan.remainingCreditsCents()
        .ifPresent(c -> evidence.put("remainingCreditsCents", Long.toString(c)));
    evidence.put(
        "projectedRunOutOn",
        runway.projectedRunOutOn().map(Object::toString).orElse(expired ? "expired" : "unknown"));
    runway.daysLeft().ifPresent(d -> evidence.put("daysLeft", Long.toString(d)));
    evidence.put("dailyBurnCents", Long.toString(runway.dailyBurnCents()));
    evidence.put("burnBasis", runway.burnBasis().name());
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
