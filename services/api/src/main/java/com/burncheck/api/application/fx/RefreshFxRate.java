package com.burncheck.api.application.fx;

import com.burncheck.api.application.port.FxRepository;
import com.burncheck.api.application.port.FxSource;
import com.burncheck.api.application.port.FxUnavailableException;
import com.burncheck.api.domain.fx.FxQuote;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Objects;

/**
 * The daily FX job: fetch the reference rate and cache it. If the fetch fails, or the published
 * rate is older than {@link FxQuote#MAX_AGE_DAYS} days, the last good rate stays and reads as stale
 * (SPEC "Currency": fall back to the last good rate).
 */
public final class RefreshFxRate {

  /** What one run did. */
  public enum Outcome {
    /** A new rate was stored. */
    FRESH,
    /** The fetch failed; the last good rate is kept and marked stale. */
    STALE,
    /** The fetch failed and there was never a good rate. */
    NONE
  }

  private final FxSource source;
  private final FxRepository repository;
  private final Clock clock;

  public RefreshFxRate(FxSource source, FxRepository repository, Clock clock) {
    this.source = Objects.requireNonNull(source);
    this.repository = Objects.requireNonNull(repository);
    this.clock = Objects.requireNonNull(clock);
  }

  public Outcome run() {
    Instant now = clock.instant();
    try {
      FxQuote quote = source.latest();
      if (!quote.freshOn(LocalDate.ofInstant(now, ZoneOffset.UTC))) {
        throw new FxUnavailableException("published rate is too old: " + quote.date());
      }
      repository.saveGood(quote, now);
      return Outcome.FRESH;
    } catch (FxUnavailableException | IllegalArgumentException e) {
      repository.markFailed(now);
      return repository.find().isPresent() ? Outcome.STALE : Outcome.NONE;
    }
  }
}
