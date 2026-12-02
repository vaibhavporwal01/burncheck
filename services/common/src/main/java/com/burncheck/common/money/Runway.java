package com.burncheck.common.money;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;

/**
 * How long the credits last (SPEC "credits runway"): the earlier of credit exhaustion at today's
 * burn and the plan's expiry.
 *
 * <p>When burn is a range the runway uses its <b>high end</b>, so the run-out date is the worst
 * case and students are warned early. {@link #burnBasis} says so, and clients label it (DECISIONS,
 * prompt 10a).
 *
 * @param dailyBurnCents the burn the projection uses (the high end), per day, rounded half up
 * @param projectedRunOutOn empty when nothing runs out: no burn (or no readable credits) and no
 *     expiry
 * @param daysLeft whole days from {@code asOf} to the run-out date, never negative
 */
public record Runway(
    LocalDate asOf,
    long dailyBurnCents,
    BurnBasis burnBasis,
    Optional<LocalDate> projectedRunOutOn,
    Optional<Long> daysLeft,
    Status status) {

  /** SPEC "States to design": amber at 14 days, red at 7. */
  public static final long WARNING_DAYS = 14;

  public static final long CRITICAL_DAYS = 7;

  public enum BurnBasis {
    /** Every cost is known, so there is one burn figure. */
    EXACT,
    /** Some cost is a range; the projection uses the high end. */
    RANGE_HIGH
  }

  public enum Status {
    OK,
    WARNING,
    CRITICAL
  }

  public Runway {
    Objects.requireNonNull(asOf);
    Objects.requireNonNull(burnBasis);
    Objects.requireNonNull(projectedRunOutOn);
    Objects.requireNonNull(daysLeft);
    Objects.requireNonNull(status);
  }

  /**
   * @param creditsRemainingCents empty when the credits are not readable (paid plans, DECISIONS
   *     #56)
   * @param planExpiresOn empty when the plan has no end date
   * @param burnMonthly total estimated burn of every finding
   */
  public static Runway project(
      LocalDate asOf,
      Optional<Long> creditsRemainingCents,
      Optional<LocalDate> planExpiresOn,
      CentsRange burnMonthly) {
    long monthlyHigh = burnMonthly.high();
    BurnBasis basis = burnMonthly.exact() ? BurnBasis.EXACT : BurnBasis.RANGE_HIGH;

    Optional<LocalDate> exhaustion =
        creditsRemainingCents
            .filter(credits -> credits == 0 || monthlyHigh > 0)
            .map(credits -> asOf.plusDays(daysOfCredit(credits, monthlyHigh)));
    Optional<LocalDate> runOut = earlier(exhaustion, planExpiresOn);
    Optional<Long> daysLeft = runOut.map(day -> Math.max(0, ChronoUnit.DAYS.between(asOf, day)));
    Status status =
        daysLeft
            .map(days ->
                days <= CRITICAL_DAYS
                    ? Status.CRITICAL
                    : days <= WARNING_DAYS ? Status.WARNING : Status.OK)
            .orElse(Status.OK);
    return new Runway(asOf, dailyCents(monthlyHigh), basis, runOut, daysLeft, status);
  }

  /**
   * Whole days the credits cover: credits / (monthly × 24 / 730), rounded down, in exact integer
   * arithmetic.
   */
  static long daysOfCredit(long creditsCents, long monthlyCents) {
    if (creditsCents == 0) {
      return 0;
    }
    return Math.multiplyExact(creditsCents, UnitPrice.HOURS_PER_MONTH)
        / Math.multiplyExact(monthlyCents, 24);
  }

  /** Monthly cents to daily cents (× 24 / 730), rounded half up. */
  static long dailyCents(long monthlyCents) {
    long scaled = Math.multiplyExact(monthlyCents, 24);
    long whole = scaled / UnitPrice.HOURS_PER_MONTH;
    return whole + (2 * (scaled % UnitPrice.HOURS_PER_MONTH) >= UnitPrice.HOURS_PER_MONTH ? 1 : 0);
  }

  private static Optional<LocalDate> earlier(Optional<LocalDate> a, Optional<LocalDate> b) {
    if (a.isEmpty()) {
      return b;
    }
    if (b.isEmpty()) {
      return a;
    }
    return Optional.of(a.get().isBefore(b.get()) ? a.get() : b.get());
  }
}
