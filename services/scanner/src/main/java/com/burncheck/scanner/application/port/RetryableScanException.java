package com.burncheck.scanner.application.port;

/** A temporary failure (throttling, a 5xx, an unreadable kill switch). SQS will retry. */
public final class RetryableScanException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public RetryableScanException(String message, Throwable cause) {
    super(message, cause);
  }
}
