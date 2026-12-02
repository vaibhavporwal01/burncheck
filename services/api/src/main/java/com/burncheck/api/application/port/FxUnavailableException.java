package com.burncheck.api.application.port;

/** The rate could not be fetched or failed validation. The message never quotes the response. */
public final class FxUnavailableException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public FxUnavailableException(String reason) {
    super(reason, null, false, false);
  }
}
