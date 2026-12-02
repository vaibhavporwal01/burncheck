package com.burncheck.scanner.domain.checks;

import static com.burncheck.scanner.domain.checks.Fixtures.NOW;
import static com.burncheck.scanner.domain.checks.Fixtures.inventory;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.burncheck.common.domain.Severity;
import com.burncheck.common.money.Runway;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.inventory.AccountPlan;
import com.burncheck.scanner.domain.inventory.Budget;
import com.burncheck.scanner.domain.inventory.Inventory;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.MetricAlarm;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BillingSetupChecksTest {

  // ---- budget-missing

  @Test
  void noBudgetIsFlaggedOnlyWhenBudgetsWereRead() {
    List<Finding> f =
        new BudgetMissingCheck().evaluate(inventory().add(Kinds.BUDGETS, List.of()).build());
    assertEquals(1, f.size());
    FixPlaceholders.assertResolvable(f);
    assertTrue(
        new BudgetMissingCheck()
            .evaluate(inventory().add(Kinds.BUDGETS, List.of(new Budget("monthly"))).build())
            .isEmpty());
    assertTrue(new BudgetMissingCheck().evaluate(inventory().build()).isEmpty());
  }

  // ---- billing-alarm-missing

  @Test
  void anEstimatedChargesAlarmSatisfiesTheCheck() {
    MetricAlarm cpu = new MetricAlarm("cpu", Set.of("AWS/EC2|CPUUtilization"));
    MetricAlarm bill = new MetricAlarm("bill", Set.of("AWS/Billing|EstimatedCharges"));
    List<Finding> f =
        new BillingAlarmMissingCheck()
            .evaluate(inventory().add(Kinds.BILLING_REGION_ALARMS, List.of(cpu)).build());
    assertEquals(1, f.size());
    assertEquals("1", f.get(0).evidence().get("alarmsInUsEast1"));
    FixPlaceholders.assertResolvable(f);
    assertTrue(
        new BillingAlarmMissingCheck()
            .evaluate(inventory().add(Kinds.BILLING_REGION_ALARMS, List.of(cpu, bill)).build())
            .isEmpty());
    assertTrue(new BillingAlarmMissingCheck().evaluate(inventory().build()).isEmpty());
  }

  // ---- credits-runway (SPEC runway card: amber at 14 days, red at 7)

  @Test
  void freePlanSeverityFollowsDaysLeft() {
    assertEquals(Optional.empty(), severity(free("ACTIVE", 15)));
    assertEquals(Optional.of(Severity.MEDIUM), severity(free("ACTIVE", 14)));
    assertEquals(Optional.of(Severity.MEDIUM), severity(free("ACTIVE", 8)));
    assertEquals(Optional.of(Severity.HIGH), severity(free("ACTIVE", 7)));
    assertEquals(Optional.of(Severity.HIGH), severity(free("ACTIVE", 0)));
    assertEquals(Optional.of(Severity.HIGH), severity(free("EXPIRED", 40)));
  }

  @Test
  void evidenceHasCreditsInCentsAndTheExpiry() {
    List<Finding> f =
        new CreditsRunwayCheck()
            .evaluate(inventory().add(Kinds.ACCOUNT_PLAN, List.of(free("ACTIVE", 10))).build());
    assertEquals("8735", f.get(0).evidence().get("remainingCreditsCents"));
    assertEquals("10", f.get(0).evidence().get("daysLeft"));
    assertEquals(NOW.plus(Duration.ofDays(10)).toString(), f.get(0).evidence().get("expiresAt"));
    FixPlaceholders.assertResolvable(f);
  }

  @Test
  void creditsUsedUpBeforeThePlanEndsDriveTheSeverity() {
    // $87.35 left, 120 days to the end date, but $300 a month ($9.86 a day) uses it up in 8 days.
    AccountPlan plan = free("ACTIVE", 120);
    Inventory inventory = inventory().add(Kinds.ACCOUNT_PLAN, List.of(plan)).build();
    Runway runway =
        ScanEvaluation.runway(inventory, new com.burncheck.common.money.CentsRange(7300, 30_000));

    List<Finding> f = new CreditsRunwayCheck().evaluate(inventory, runway);

    assertEquals(Severity.MEDIUM, f.get(0).severity());
    assertEquals("8", f.get(0).evidence().get("daysLeft"));
    assertEquals("986", f.get(0).evidence().get("dailyBurnCents"));
    assertEquals("RANGE_HIGH", f.get(0).evidence().get("burnBasis"));
    FixPlaceholders.assertResolvable(f);
  }

  @Test
  void paidAndPlanlessAccountsAreNotChecked() {
    AccountPlan paid =
        new AccountPlan(
            "PAID",
            Optional.of("ACTIVE"),
            Optional.empty(),
            Optional.of(NOW.plus(Duration.ofDays(1))));
    AccountPlan none =
        new AccountPlan(AccountPlan.NONE, Optional.empty(), Optional.empty(), Optional.empty());
    assertTrue(
        new CreditsRunwayCheck()
            .evaluate(inventory().add(Kinds.ACCOUNT_PLAN, List.of(paid, none)).build())
            .isEmpty());
  }

  private static AccountPlan free(String status, int daysLeft) {
    return new AccountPlan(
        "FREE",
        Optional.of(status),
        Optional.of(8735L),
        Optional.of(NOW.plus(Duration.ofDays(daysLeft))));
  }

  private static Optional<Severity> severity(AccountPlan plan) {
    return new CreditsRunwayCheck()
        .evaluate(inventory().add(Kinds.ACCOUNT_PLAN, List.of(plan)).build()).stream()
            .findFirst()
            .map(Finding::severity);
  }
}
