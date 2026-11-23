package com.burncheck.scanner.application.port;

/** The student's role refused AssumeRole. Retrying will not help. */
public final class AssumeRoleDeniedException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public AssumeRoleDeniedException(String message, Throwable cause) {
    super(message, cause);
  }
}
