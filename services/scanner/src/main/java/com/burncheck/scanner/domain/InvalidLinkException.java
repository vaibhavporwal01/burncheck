package com.burncheck.scanner.domain;

/** A stored link that cannot be scanned as it is. Messages never contain secrets or ARNs. */
public final class InvalidLinkException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public InvalidLinkException(String message) {
    super(message);
  }
}
