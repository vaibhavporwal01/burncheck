package com.burncheck.scanner.domain.checks;

import com.burncheck.common.checks.CheckCategory;
import com.burncheck.common.checks.CheckRegistry;
import com.burncheck.common.money.CentsRange;
import com.burncheck.common.money.Runway;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.inventory.AccountPlan;
import com.burncheck.scanner.domain.inventory.Inventory;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.pricing.PriceTable;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Runs every check for one scan, in the order the runway needs: every check with prices first, then
 * the total burn, then the runway, then the checks that read the runway.
 *
 * @param burnMonthly the sum of every finding's estimate (unpriced findings add nothing)
 * @param unpriced true when a credit-burner finding has no estimate, so the burn is incomplete
 */
public record ScanEvaluation(
    List<Finding> findings, CentsRange burnMonthly, Runway runway, boolean unpriced) {

  public ScanEvaluation {
    findings = List.copyOf(findings);
    Objects.requireNonNull(burnMonthly);
    Objects.requireNonNull(runway);
  }

  public static ScanEvaluation run(List<Check> checks, Inventory inventory, PriceTable prices) {
    List<Finding> findings = new ArrayList<>();
    for (Check check : checks) {
      if (!(check instanceof RunwayCheck)) {
        findings.addAll(check.evaluate(inventory, prices));
      }
    }
    CentsRange burn =
        findings.stream()
            .map(Finding::monthlyCost)
            .flatMap(Optional::stream)
            .reduce(CentsRange.ZERO, CentsRange::plus);
    boolean unpriced =
        findings.stream()
            .anyMatch(f ->
                f.monthlyCost().isEmpty()
                    && CheckRegistry.byId(f.checkId())
                        .map(d -> d.category() == CheckCategory.CREDIT_BURNER)
                        .orElse(false));
    Runway runway = runway(inventory, burn);
    for (Check check : checks) {
      if (check instanceof RunwayCheck runwayCheck) {
        findings.addAll(runwayCheck.evaluate(inventory, runway));
      }
    }
    return new ScanEvaluation(findings, burn, runway, unpriced);
  }

  /**
   * The runway on the scan's day (UTC). Credits and the end date are read only from a Free plan;
   * other plans get a burn figure and no run-out date.
   */
  static Runway runway(Inventory inventory, CentsRange burn) {
    Optional<AccountPlan> free =
        inventory.all(Kinds.ACCOUNT_PLAN).stream().filter(AccountPlan::free).findFirst();
    LocalDate today = LocalDate.ofInstant(inventory.readAt(), ZoneOffset.UTC);
    return Runway.project(
        today,
        free.flatMap(AccountPlan::remainingCreditsCents),
        free.flatMap(AccountPlan::expiresAt).map(at -> LocalDate.ofInstant(at, ZoneOffset.UTC)),
        burn);
  }
}
