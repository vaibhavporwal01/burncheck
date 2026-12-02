package com.burncheck.common.money;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * A list price per unit (an hour, a GB-month, a GB processed) in integer nano-USD (10^-9 USD).
 *
 * <p>The AWS Price List gives up to 10 decimal places of USD; nano-USD keeps every real price exact
 * (the smallest we use, CloudWatch Logs storage at $0.03 per GB-month, is 30,000,000) and fits a
 * long with room for any quantity a student account has. Amounts are rounded to cents once, at the
 * end, half up ({@link #cents(long)}).
 */
public record UnitPrice(long nanoUsd) {

  /** AWS's convention for a month of hours, used on every pricing page. */
  public static final long HOURS_PER_MONTH = 730;

  private static final long NANO_PER_CENT = 10_000_000L;

  public UnitPrice {
    if (nanoUsd < 0) {
      throw new IllegalArgumentException("price must not be negative, got " + nanoUsd);
    }
  }

  /**
   * Parses a Price List USD amount such as {@code "0.0116000000"}. Digits beyond the ninth decimal
   * are rounded half up.
   *
   * @throws NumberFormatException if the text is not a plain decimal
   */
  public static UnitPrice ofUsd(String usd) {
    BigDecimal nano = new BigDecimal(usd).setScale(9, RoundingMode.HALF_UP).movePointRight(9);
    return new UnitPrice(nano.longValueExact());
  }

  /** {@code quantity} units at this price, in nano-USD. */
  public long nanoFor(long quantity) {
    return Math.multiplyExact(nanoUsd, quantity);
  }

  /** Monthly cost of {@code count} things billed by the hour, in cents. */
  public long monthlyCentsPerHour(long count) {
    return cents(Math.multiplyExact(nanoFor(count), HOURS_PER_MONTH));
  }

  /** Nano-USD to cents, rounded half up. */
  public static long cents(long nanoUsd) {
    if (nanoUsd < 0) {
      throw new IllegalArgumentException("amount must not be negative, got " + nanoUsd);
    }
    return nanoUsd / NANO_PER_CENT + (nanoUsd % NANO_PER_CENT >= NANO_PER_CENT / 2 ? 1 : 0);
  }
}
