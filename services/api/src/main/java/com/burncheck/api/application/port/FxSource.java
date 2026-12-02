package com.burncheck.api.application.port;

import com.burncheck.api.domain.fx.FxQuote;

/** Fetches the latest published USD to INR reference rate. */
public interface FxSource {

  /**
   * @throws FxUnavailableException when the rate cannot be fetched or is not valid
   */
  FxQuote latest();
}
