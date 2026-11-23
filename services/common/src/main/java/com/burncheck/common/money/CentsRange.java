package com.burncheck.common.money;

/**
 * An estimated amount in integer USD cents, as a range because usage is often unknown. A point
 * estimate has {@code low == high}.
 */
public record CentsRange(long low, long high) {

  public CentsRange {
    if (low < 0 || high < low) {
      throw new IllegalArgumentException("need 0 <= low <= high, got " + low + ".." + high);
    }
  }

  public static CentsRange exactly(long cents) {
    return new CentsRange(cents, cents);
  }
}
