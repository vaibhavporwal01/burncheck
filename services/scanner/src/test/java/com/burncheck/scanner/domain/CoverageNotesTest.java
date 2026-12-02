package com.burncheck.scanner.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.burncheck.common.checks.CheckRegistry;
import com.burncheck.common.checks.CoverageNote;
import com.burncheck.scanner.domain.inventory.AccountPlan;
import com.burncheck.scanner.domain.inventory.Inventory;
import com.burncheck.scanner.domain.inventory.Kinds;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CoverageNotesTest {

  private static final Instant NOW = Instant.parse("2026-11-29T12:00:00Z");

  @Test
  void freePlanAccountsGetTheThreeFixedNotes() {
    List<CoverageNote> notes = CoverageNotes.forScan(withPlan("FREE"));
    assertEquals(
        List.of(
            CheckRegistry.S3_ACL_NOT_CHECKED,
            CheckRegistry.ELASTICACHE_SERVERLESS_NOT_CHECKED,
            CheckRegistry.EKS_OPENSEARCH_COUNT_ONLY),
        notes);
  }

  @Test
  void paidPlanlessOrUnreadPlansAlsoGetThePromoCreditsNote() {
    assertTrue(
        CoverageNotes.forScan(withPlan("PAID")).contains(CheckRegistry.PROMO_CREDITS_NOT_CHECKED));
    assertTrue(
        CoverageNotes.forScan(withPlan(AccountPlan.NONE))
            .contains(CheckRegistry.PROMO_CREDITS_NOT_CHECKED));
    assertEquals(
        List.of(
            CheckRegistry.S3_ACL_NOT_CHECKED,
            CheckRegistry.ELASTICACHE_SERVERLESS_NOT_CHECKED,
            CheckRegistry.EKS_OPENSEARCH_COUNT_ONLY,
            CheckRegistry.PROMO_CREDITS_NOT_CHECKED),
        CoverageNotes.forScan(Inventory.builder("111122223333", List.of(), NOW).build()));
  }

  @Test
  void thePriceNoteAppearsOnlyWhenSomethingWasNotPriced() {
    assertFalse(
        CoverageNotes.forScan(withPlan("FREE"), false).contains(CheckRegistry.PRICE_UNAVAILABLE));
    assertTrue(
        CoverageNotes.forScan(withPlan("FREE"), true).contains(CheckRegistry.PRICE_UNAVAILABLE));
  }

  @Test
  void notesNeverMakeAScanPartial() {
    ScanOutcome outcome =
        ScanOutcome.finished(List.of(), List.of(), CheckRegistry.NOT_CHECKED, NOW);
    assertEquals(ScanStatus.COMPLETED, outcome.status());
    assertEquals(CheckRegistry.NOT_CHECKED.size(), outcome.notes().size());
    assertFalse(ScanOutcome.failed(ScanStatus.FAILED, "X", NOW).notes().iterator().hasNext());
  }

  private static Inventory withPlan(String type) {
    return Inventory.builder("111122223333", List.of(), NOW)
        .add(
            Kinds.ACCOUNT_PLAN,
            List.of(new AccountPlan(type, Optional.empty(), Optional.empty(), Optional.empty())))
        .build();
  }
}
