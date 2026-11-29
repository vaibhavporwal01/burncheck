package com.burncheck.scanner.domain.inventory;

import java.time.Instant;
import java.util.Optional;

/**
 * The account plan (freetier:GetAccountPlanState).
 *
 * @param type "FREE", "PAID", or "NONE" when the account has no plan state (legacy accounts)
 * @param status "NOT_STARTED", "ACTIVE", "EXPIRED", or empty
 * @param remainingCreditsCents remaining credits in USD cents, empty when not reported in USD
 */
public record AccountPlan(
    String type,
    Optional<String> status,
    Optional<Long> remainingCreditsCents,
    Optional<Instant> expiresAt) {

  public static final String FREE = "FREE";
  public static final String NONE = "NONE";

  public boolean free() {
    return FREE.equals(type);
  }
}
