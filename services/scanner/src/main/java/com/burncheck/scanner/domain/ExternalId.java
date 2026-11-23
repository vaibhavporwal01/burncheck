package com.burncheck.scanner.domain;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * The per-link secret the student's role requires on AssumeRole (SPEC "Security design baseline").
 * It is read from the link at scan time, handed only to STS, and never printed: {@link #toString()}
 * is redacted, and only {@link #reveal()} returns the value.
 */
public final class ExternalId {

  /** Same rule as the template's ExternalId parameter: 32 to 128 characters of this set. */
  private static final Pattern FORMAT = Pattern.compile("^[A-Za-z0-9_+=,.@:/-]{32,128}$");

  private final String value;

  private ExternalId(String value) {
    this.value = value;
  }

  public static ExternalId of(String value) {
    Objects.requireNonNull(value, "externalId");
    if (!FORMAT.matcher(value).matches()) {
      // The message never contains the value.
      throw new InvalidLinkException("ExternalId does not match the template's format");
    }
    return new ExternalId(value);
  }

  /** The secret itself. Call only to pass it to sts:AssumeRole. */
  public String reveal() {
    return value;
  }

  @Override
  public String toString() {
    return "ExternalId[redacted]";
  }
}
