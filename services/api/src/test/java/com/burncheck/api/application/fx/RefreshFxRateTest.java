package com.burncheck.api.application.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.burncheck.api.application.port.FxRepository;
import com.burncheck.api.application.port.FxSource;
import com.burncheck.api.application.port.FxUnavailableException;
import com.burncheck.api.domain.fx.FxQuote;
import com.burncheck.api.domain.fx.FxRate;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class RefreshFxRateTest {

  private static final Instant NOW = Instant.parse("2026-12-02T16:30:00Z");
  private static final FxQuote TODAY =
      new FxQuote(new BigDecimal("92.99"), LocalDate.of(2026, 12, 2));
  private static final FxQuote LAST_WEEK =
      new FxQuote(new BigDecimal("92.40"), LocalDate.of(2026, 11, 24));

  private final InMemory repository = new InMemory();

  @Test
  void aGoodFetchIsStoredFresh() {
    assertEquals(RefreshFxRate.Outcome.FRESH, refresh(() -> TODAY).run());
    FxRate rate = repository.find().orElseThrow();
    assertEquals(TODAY, rate.quote());
    assertEquals(NOW, rate.fetchedAt());
    assertFalse(rate.stale());
    assertEquals(new GetUsdInrRate(repository).get(), Optional.of(rate));
  }

  @Test
  void aFailedFetchKeepsTheLastGoodRateAndMarksItStale() {
    repository.saveGood(TODAY, NOW.minusSeconds(86_400));

    assertEquals(RefreshFxRate.Outcome.STALE, refresh(() -> fail()).run());

    FxRate rate = repository.find().orElseThrow();
    assertEquals(TODAY, rate.quote());
    assertTrue(rate.stale());
  }

  @Test
  void aRateOlderThanAWeekCountsAsAFailedFetch() {
    repository.saveGood(TODAY, NOW.minusSeconds(86_400));
    assertEquals(
        RefreshFxRate.Outcome.STALE,
        refresh(() -> new FxQuote(LAST_WEEK.rate(), LocalDate.of(2026, 11, 20))).run());
    assertEquals(TODAY, repository.find().orElseThrow().quote());
  }

  @Test
  void aFailureBeforeAnyGoodRateLeavesNothing() {
    assertEquals(RefreshFxRate.Outcome.NONE, refresh(() -> fail()).run());
    assertEquals(Optional.empty(), new GetUsdInrRate(repository).get());
  }

  private RefreshFxRate refresh(FxSource source) {
    return new RefreshFxRate(source, repository, Clock.fixed(NOW, ZoneOffset.UTC));
  }

  private static FxQuote fail() {
    throw new FxUnavailableException("HTTP 503");
  }

  /** Mirrors DynamoFxRepository: a failure never touches the last good rate. */
  private static final class InMemory implements FxRepository {
    private FxQuote quote;
    private Instant fetchedAt;
    private boolean lastOk;

    @Override
    public Optional<FxRate> find() {
      return quote == null ? Optional.empty() : Optional.of(new FxRate(quote, fetchedAt, !lastOk));
    }

    @Override
    public void saveGood(FxQuote q, Instant at) {
      quote = q;
      fetchedAt = at;
      lastOk = true;
    }

    @Override
    public void markFailed(Instant at) {
      lastOk = false;
    }
  }
}
