package com.burncheck.api.domain.fx;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * One USD to INR reference rate as published (ECB via Frankfurter), checked before it is stored.
 * Display only: money is always stored and computed in USD cents (SPEC "Currency").
 *
 * @param rate INR per USD
 * @param date the ECB reference date
 */
public record FxQuote(BigDecimal rate, LocalDate date) {

  /** Wide bounds that still reject a parsing or unit mistake (the rate was 92.99 on 2026-12-02). */
  public static final BigDecimal MIN = BigDecimal.ONE;

  public static final BigDecimal MAX = BigDecimal.valueOf(1000);

  /** A published rate older than this is treated as a failed fetch, not as today's rate. */
  public static final int MAX_AGE_DAYS = 7;

  public FxQuote {
    Objects.requireNonNull(rate);
    Objects.requireNonNull(date);
    if (rate.compareTo(MIN) < 0 || rate.compareTo(MAX) > 0) {
      throw new IllegalArgumentException("USD to INR rate out of range: " + rate.toPlainString());
    }
  }

  /** True when {@code date} is no more than {@link #MAX_AGE_DAYS} days before {@code today}. */
  public boolean freshOn(LocalDate today) {
    return !date.isAfter(today.plusDays(1)) && !date.isBefore(today.minusDays(MAX_AGE_DAYS));
  }
}
