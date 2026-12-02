package com.burncheck.api.application.port;

import com.burncheck.api.domain.fx.FxQuote;
import com.burncheck.api.domain.fx.FxRate;
import java.time.Instant;
import java.util.Optional;

/** The cached rate. */
public interface FxRepository {

  /** The last good rate, if one was ever fetched. */
  Optional<FxRate> find();

  /** Stores a good quote and marks the rate fresh. */
  void saveGood(FxQuote quote, Instant fetchedAt);

  /** Records a failed attempt; the last good rate stays and reads as stale. */
  void markFailed(Instant attemptedAt);
}
