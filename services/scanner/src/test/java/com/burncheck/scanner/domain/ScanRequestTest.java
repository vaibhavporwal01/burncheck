package com.burncheck.scanner.domain;

import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class ScanRequestTest {

  private static final String UUID = "0193a1b2-7c4d-7e8f-9a0b-1c2d3e4f5a6b";

  @Test
  void acceptsAFirebaseUidAndUuids() {
    new ScanRequest("aZ09aZ09aZ09aZ09aZ09aZ09aZ09", UUID, UUID);
    new ScanRequest("dev-test-student", UUID, UUID);
  }

  @Test
  void refusesMalformedFields() {
    assertThrows(IllegalArgumentException.class, () -> new ScanRequest("a b", UUID, UUID));
    assertThrows(IllegalArgumentException.class, () -> new ScanRequest("u", "not-a-uuid", UUID));
    assertThrows(
        IllegalArgumentException.class, () -> new ScanRequest("u", UUID, UUID.toUpperCase()));
    assertThrows(IllegalArgumentException.class, () -> new ScanRequest("", UUID, UUID));
    assertThrows(NullPointerException.class, () -> new ScanRequest(null, UUID, UUID));
  }
}
