package com.burncheck.api.domain.fx;

import java.time.Instant;
import java.util.Objects;

/**
 * The rate clients get (contract {@code FxRate}): the last good quote, and whether the latest fetch
 * failed so that this is an older rate.
 */
public record FxRate(FxQuote quote, Instant fetchedAt, boolean stale) {

  public FxRate {
    Objects.requireNonNull(quote);
    Objects.requireNonNull(fetchedAt);
  }
}
