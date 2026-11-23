package com.burncheck.common.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.burncheck.common.security.UntrustedText;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class FindingIdTest {

  private static final String LINK = "0193a1b2-7c4d-7e8f-9a0b-1c2d3e4f5a6b";

  @Test
  void matchesTheRfcUuidV5Vector() {
    // RFC 9562 / Python uuid.uuid5(uuid.NAMESPACE_DNS, "www.example.com")
    UUID dns = UUID.fromString("6ba7b810-9dad-11d1-80b4-00c04fd430c8");
    assertEquals(
        UUID.fromString("2ed6657d-e927-568b-95e1-2665a8aea6a2"),
        FindingId.uuidV5(dns, "www.example.com"));
  }

  @Test
  void isStableAndVersion5() {
    UUID id = FindingId.of(LINK, "ec2-running", "arn:aws:ec2:ap-south-1:111122223333:instance/i-1");
    assertEquals(
        id, FindingId.of(LINK, "ec2-running", "arn:aws:ec2:ap-south-1:111122223333:instance/i-1"));
    assertEquals(5, id.version());
    assertEquals(2, id.variant());
  }

  @Test
  void changesWithEachPart() {
    UUID base = FindingId.of(LINK, "ec2-running", "r1");
    assertNotEquals(base, FindingId.of("other-link", "ec2-running", "r1"));
    assertNotEquals(base, FindingId.of(LINK, "root-mfa", "r1"));
    assertNotEquals(base, FindingId.of(LINK, "ec2-running", "r2"));
  }

  /** Identity uses the full raw identifier; the 64-character display text is not unique. */
  @Test
  void longNamesSharingA64CharacterPrefixGetDifferentIds() {
    String prefix = "a".repeat(UntrustedText.MAX_CODE_POINTS);
    String first = "arn:aws:logs:ap-south-1:111122223333:log-group:" + prefix + "-first";
    String second = "arn:aws:logs:ap-south-1:111122223333:log-group:" + prefix + "-second";
    String firstName = prefix + "-first";
    String secondName = prefix + "-second";

    assertEquals(UntrustedText.of(firstName), UntrustedText.of(secondName));
    assertNotEquals(
        FindingId.of(LINK, "log-group-never-expires", first),
        FindingId.of(LINK, "log-group-never-expires", second));
  }

  @Test
  void rejectsBlankParts() {
    assertThrows(IllegalArgumentException.class, () -> FindingId.of(LINK, "x", " "));
    assertThrows(NullPointerException.class, () -> FindingId.of(null, "x", "r"));
  }
}
