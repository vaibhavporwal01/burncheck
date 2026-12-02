package com.burncheck.common.money;

/**
 * An estimated amount in integer USD cents, as a range because usage is often unknown. A point
 * estimate has {@code low == high}.
 */
public record CentsRange(long low, long high) {

  public static final CentsRange ZERO = new CentsRange(0, 0);

  public CentsRange {
    if (low < 0 || high < low) {
      throw new IllegalArgumentException("need 0 <= low <= high, got " + low + ".." + high);
    }
  }

  public static CentsRange exactly(long cents) {
    return new CentsRange(cents, cents);
  }

  /** True when usage or size is known, so there is one number. */
  public boolean exact() {
    return low == high;
  }

  public CentsRange plus(CentsRange other) {
    return new CentsRange(Math.addExact(low, other.low), Math.addExact(high, other.high));
  }

  public CentsRange times(long count) {
    if (count < 0) {
      throw new IllegalArgumentException("count must not be negative, got " + count);
    }
    return new CentsRange(Math.multiplyExact(low, count), Math.multiplyExact(high, count));
  }
}
