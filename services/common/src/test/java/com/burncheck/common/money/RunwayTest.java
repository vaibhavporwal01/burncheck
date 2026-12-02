package com.burncheck.common.money;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.burncheck.common.money.Runway.BurnBasis;
import com.burncheck.common.money.Runway.Status;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class RunwayTest {

  private static final LocalDate TODAY = LocalDate.of(2026, 12, 2);

  @Test
  void creditsRunOutBeforeThePlanEnds() {
    // $73.00 a month is $2.40 a day; $100 of credit lasts 41.67 -> 41 whole days.
    Runway runway =
        Runway.project(
            TODAY,
            Optional.of(10_000L),
            Optional.of(TODAY.plusDays(120)),
            CentsRange.exactly(7300));

    assertEquals(240, runway.dailyBurnCents());
    assertEquals(Optional.of(TODAY.plusDays(41)), runway.projectedRunOutOn());
    assertEquals(Optional.of(41L), runway.daysLeft());
    assertEquals(Status.OK, runway.status());
    assertEquals(BurnBasis.EXACT, runway.burnBasis());
  }

  @Test
  void thePlanEndsBeforeTheCreditsRunOut() {
    Runway runway =
        Runway.project(
            TODAY, Optional.of(10_000L), Optional.of(TODAY.plusDays(10)), CentsRange.exactly(7300));

    assertEquals(Optional.of(TODAY.plusDays(10)), runway.projectedRunOutOn());
    assertEquals(Status.WARNING, runway.status());
  }

  @Test
  void aRangeProjectsFromTheHighEndAndSaysSo() {
    // Low end alone would give 41 days; the high end ($146/month, $4.80/day) gives 20.
    Runway runway =
        Runway.project(TODAY, Optional.of(10_000L), Optional.empty(), new CentsRange(7300, 14_600));

    assertEquals(480, runway.dailyBurnCents());
    assertEquals(Optional.of(TODAY.plusDays(20)), runway.projectedRunOutOn());
    assertEquals(BurnBasis.RANGE_HIGH, runway.burnBasis());
  }

  @Test
  void noBurnAndNoExpiryMeansNothingRunsOut() {
    Runway runway = Runway.project(TODAY, Optional.of(10_000L), Optional.empty(), CentsRange.ZERO);

    assertEquals(0, runway.dailyBurnCents());
    assertEquals(Optional.empty(), runway.projectedRunOutOn());
    assertEquals(Optional.empty(), runway.daysLeft());
    assertEquals(Status.OK, runway.status());
  }

  @Test
  void noBurnStillEndsAtThePlanExpiry() {
    Runway runway =
        Runway.project(
            TODAY, Optional.of(10_000L), Optional.of(TODAY.plusDays(5)), CentsRange.ZERO);

    assertEquals(Optional.of(5L), runway.daysLeft());
    assertEquals(Status.CRITICAL, runway.status());
  }

  @Test
  void unreadableCreditsUseOnlyTheExpiry() {
    Runway runway =
        Runway.project(TODAY, Optional.empty(), Optional.empty(), CentsRange.exactly(7300));

    assertEquals(Optional.empty(), runway.projectedRunOutOn());
    assertEquals(240, runway.dailyBurnCents());
  }

  @Test
  void noCreditsLeftRunsOutToday() {
    Runway runway = Runway.project(TODAY, Optional.of(0L), Optional.empty(), CentsRange.ZERO);

    assertEquals(Optional.of(TODAY), runway.projectedRunOutOn());
    assertEquals(Optional.of(0L), runway.daysLeft());
    assertEquals(Status.CRITICAL, runway.status());
  }

  @Test
  void anExpiredPlanHasZeroDaysLeftNotNegative() {
    Runway runway =
        Runway.project(TODAY, Optional.empty(), Optional.of(TODAY.minusDays(3)), CentsRange.ZERO);

    assertEquals(Optional.of(TODAY.minusDays(3)), runway.projectedRunOutOn());
    assertEquals(Optional.of(0L), runway.daysLeft());
    assertEquals(Status.CRITICAL, runway.status());
  }

  @Test
  void thresholdsMatchTheRunwayCardAtFourteenAndSevenDays() {
    assertEquals(Status.OK, statusAt(15));
    assertEquals(Status.WARNING, statusAt(14));
    assertEquals(Status.WARNING, statusAt(8));
    assertEquals(Status.CRITICAL, statusAt(7));
  }

  @Test
  void dailyCentsRoundHalfUp() {
    // 1 cent a month is 0.033 cents a day -> 0; 16 cents -> 0.526 -> 1.
    assertEquals(0, Runway.dailyCents(1));
    assertEquals(1, Runway.dailyCents(16));
    assertEquals(0, Runway.dailyCents(0));
  }

  private static Status statusAt(int days) {
    return Runway.project(
            TODAY, Optional.empty(), Optional.of(TODAY.plusDays(days)), CentsRange.ZERO)
        .status();
  }
}
