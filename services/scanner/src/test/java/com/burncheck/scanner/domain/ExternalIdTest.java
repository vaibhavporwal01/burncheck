package com.burncheck.scanner.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class ExternalIdTest {

  private static final String SECRET = "test-external-id-0123456789abcdefABCDEF";

  @Test
  void toStringIsRedacted() {
    ExternalId id = ExternalId.of(SECRET);
    assertEquals("ExternalId[redacted]", id.toString());
    assertEquals(SECRET, id.reveal());
  }

  @Test
  void refusesTheWrongFormatWithoutEchoingTheValue() {
    String tooShort = "short-secret-value";
    InvalidLinkException e =
        assertThrows(InvalidLinkException.class, () -> ExternalId.of(tooShort));
    assertFalse(e.getMessage().contains(tooShort));
    assertThrows(InvalidLinkException.class, () -> ExternalId.of(SECRET + " space"));
    assertThrows(InvalidLinkException.class, () -> ExternalId.of("x".repeat(129)));
  }
}
