package com.burncheck.scanner.domain.checks;

import static com.burncheck.scanner.domain.checks.Fixtures.NOW;
import static com.burncheck.scanner.domain.checks.Fixtures.inventory;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.burncheck.common.checks.CheckCategory;
import com.burncheck.common.checks.CheckRegistry;
import com.burncheck.common.domain.Severity;
import com.burncheck.common.money.CentsRange;
import com.burncheck.common.money.Runway;
import com.burncheck.common.money.UnitPrice;
import com.burncheck.common.security.UntrustedText;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.inventory.AccountPlan;
import com.burncheck.scanner.domain.inventory.EksCluster;
import com.burncheck.scanner.domain.inventory.Inventory;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.pricing.PriceKeys;
import com.burncheck.scanner.domain.pricing.PriceTable;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ScanEvaluationTest {

  private static final String R = "ap-south-1";

  private static final PriceTable PRICES =
      PriceTable.builder()
          .put(R, PriceKeys.EC2, "t3.micro", UnitPrice.ofUsd("0.0112"))
          .put(R, PriceKeys.EKS, PriceKeys.EKS_CLUSTER_HOUR, UnitPrice.ofUsd("0.10"))
          .put(R, PriceKeys.EKS, PriceKeys.EKS_EXTENDED_SUPPORT_HOUR, UnitPrice.ofUsd("0.50"))
          .build();

  @Test
  void burnAddsEveryEstimateAndTheRunwayUsesItsHighEnd() {
    // EC2 $8.18 exact + EKS $73.00 to $438.00 = $81.18 to $446.18 a month.
    Inventory inventory =
        inventory()
            .add(Kinds.EC2_INSTANCES, List.of(Fixtures.ec2(R, "i-1", "running")))
            .add(Kinds.EKS_CLUSTERS, List.of(new EksCluster(R, "demo", UntrustedText.of("demo"))))
            .add(Kinds.ACCOUNT_PLAN, List.of(free(10_000L, 120)))
            .build();

    ScanEvaluation evaluation = ScanEvaluation.run(Checks.ALL, inventory, PRICES);

    assertEquals(new CentsRange(8118, 44_618), evaluation.burnMonthly());
    assertEquals(Runway.BurnBasis.RANGE_HIGH, evaluation.runway().burnBasis());
    // $100 of credit at $446.18 a month (14.67 a day) lasts 6 whole days.
    assertEquals(Optional.of(6L), evaluation.runway().daysLeft());
    assertFalse(evaluation.unpriced());

    Finding runway = only(evaluation, "credits-runway");
    assertEquals(Severity.HIGH, runway.severity());
    assertEquals("RANGE_HIGH", runway.evidence().get("burnBasis"));
    assertEquals(LocalDate.of(2026, 12, 5).toString(), runway.evidence().get("projectedRunOutOn"));
    FixPlaceholders.assertResolvable(List.of(runway));
  }

  @Test
  void theSamePlanWithLittleBurnRunsToItsEndDate() {
    Inventory inventory =
        inventory()
            .add(Kinds.EC2_INSTANCES, List.of(Fixtures.ec2(R, "i-1", "running")))
            .add(Kinds.ACCOUNT_PLAN, List.of(free(10_000L, 120)))
            .build();

    ScanEvaluation evaluation = ScanEvaluation.run(Checks.ALL, inventory, PRICES);

    assertEquals(CentsRange.exactly(818), evaluation.burnMonthly());
    assertEquals(Runway.BurnBasis.EXACT, evaluation.runway().burnBasis());
    assertTrue(evaluation.findings().stream().noneMatch(f -> f.checkId().equals("credits-runway")));
  }

  @Test
  void aCostFindingWithoutAPriceIsUnpricedAndAddsNothing() {
    Inventory inventory =
        inventory().add(Kinds.EC2_INSTANCES, List.of(Fixtures.ec2(R, "i-1", "running"))).build();

    ScanEvaluation evaluation = ScanEvaluation.run(Checks.ALL, inventory, PriceTable.EMPTY);

    assertTrue(evaluation.unpriced());
    assertEquals(CentsRange.ZERO, evaluation.burnMonthly());
  }

  @Test
  void securityFindingsCostNothingAndAreNotUnpriced() {
    // Budgets were read and there are none: budget-missing fires, and costs nothing.
    Inventory inventory = inventory().add(Kinds.BUDGETS, List.of()).build();

    ScanEvaluation evaluation = ScanEvaluation.run(Checks.ALL, inventory, PriceTable.EMPTY);

    assertTrue(evaluation.findings().stream().anyMatch(f -> f.checkId().equals("budget-missing")));
    assertTrue(evaluation.findings().stream().allMatch(f -> f.monthlyCost().isEmpty()));
    assertFalse(evaluation.unpriced());
  }

  @Test
  void everyCreditBurnerCheckPricesWhatItFinds() {
    for (Check check : Checks.ALL) {
      if (check.definition().category() != CheckCategory.CREDIT_BURNER) {
        continue;
      }
      assertTrue(
          overridesPricedEvaluate(check),
          check.definition().id() + " must override evaluate(Inventory, PriceTable)");
    }
    assertEquals(
        14,
        CheckRegistry.ALL.stream()
            .filter(c -> c.active() && c.category() == CheckCategory.CREDIT_BURNER)
            .count());
  }

  private static boolean overridesPricedEvaluate(Check check) {
    try {
      return check
              .getClass()
              .getMethod("evaluate", Inventory.class, PriceTable.class)
              .getDeclaringClass()
          == check.getClass();
    } catch (NoSuchMethodException e) {
      return false;
    }
  }

  private static Finding only(ScanEvaluation evaluation, String checkId) {
    List<Finding> found =
        evaluation.findings().stream().filter(f -> f.checkId().equals(checkId)).toList();
    assertEquals(1, found.size(), checkId);
    return found.get(0);
  }

  private static AccountPlan free(long creditsCents, int daysToExpiry) {
    return new AccountPlan(
        "FREE",
        Optional.of("ACTIVE"),
        Optional.of(creditsCents),
        Optional.of(NOW.plus(Duration.ofDays(daysToExpiry))));
  }
}
