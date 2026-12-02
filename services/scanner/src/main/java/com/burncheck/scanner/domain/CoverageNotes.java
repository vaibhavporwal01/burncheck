package com.burncheck.scanner.domain;

import com.burncheck.common.checks.CheckRegistry;
import com.burncheck.common.checks.CoverageNote;
import com.burncheck.scanner.domain.inventory.AccountPlan;
import com.burncheck.scanner.domain.inventory.Inventory;
import com.burncheck.scanner.domain.inventory.Kinds;
import java.util.List;

/**
 * Picks the coverage notes for a finished scan. Every note is a fixed limit of a check, except the
 * promotional-credits note, which only applies when the account is not on the Free plan (or its
 * plan could not be read): only Free plan credits are read, and the price-unavailable note, which
 * only applies when some resource had no list price.
 */
public final class CoverageNotes {

  private CoverageNotes() {}

  public static List<CoverageNote> forScan(Inventory inventory) {
    return forScan(inventory, false);
  }

  /**
   * @param unpriced true when a resource that costs money had no list price, so the
   *     price-unavailable note applies
   */
  public static List<CoverageNote> forScan(Inventory inventory, boolean unpriced) {
    boolean freePlan = inventory.all(Kinds.ACCOUNT_PLAN).stream().anyMatch(AccountPlan::free);
    return CheckRegistry.NOT_CHECKED.stream()
        .filter(note -> !(note.equals(CheckRegistry.PROMO_CREDITS_NOT_CHECKED) && freePlan))
        .filter(note -> !note.equals(CheckRegistry.PRICE_UNAVAILABLE) || unpriced)
        .toList();
  }
}
