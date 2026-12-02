package com.burncheck.api.application.fx;

import com.burncheck.api.application.port.FxRepository;
import com.burncheck.api.domain.fx.FxRate;
import java.util.Objects;
import java.util.Optional;

/**
 * Reads the cached rate for {@code GET /fx/usd-inr} (wired with auth in prompt 11, DECISIONS #68).
 */
public final class GetUsdInrRate {

  private final FxRepository repository;

  public GetUsdInrRate(FxRepository repository) {
    this.repository = Objects.requireNonNull(repository);
  }

  /** Empty until the first good fetch; the client then falls back to USD only. */
  public Optional<FxRate> get() {
    return repository.find();
  }
}
