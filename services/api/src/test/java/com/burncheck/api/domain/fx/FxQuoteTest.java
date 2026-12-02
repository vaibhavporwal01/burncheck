package com.burncheck.api.domain.fx;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class FxQuoteTest {

  private static final LocalDate TODAY = LocalDate.of(2026, 12, 2);

  @Test
  void refusesRatesOutsideTheSanityBounds() {
    assertThrows(
        IllegalArgumentException.class, () -> new FxQuote(new BigDecimal("0.0107"), TODAY));
    assertThrows(IllegalArgumentException.class, () -> new FxQuote(new BigDecimal("9299"), TODAY));
  }

  @Test
  void isFreshForAWeekBecauseTheEcbSkipsWeekendsAndHolidays() {
    assertTrue(new FxQuote(new BigDecimal("92.99"), TODAY).freshOn(TODAY));
    assertTrue(new FxQuote(new BigDecimal("92.99"), TODAY.minusDays(7)).freshOn(TODAY));
    assertFalse(new FxQuote(new BigDecimal("92.99"), TODAY.minusDays(8)).freshOn(TODAY));
    assertFalse(new FxQuote(new BigDecimal("92.99"), TODAY.plusDays(2)).freshOn(TODAY));
  }
}
