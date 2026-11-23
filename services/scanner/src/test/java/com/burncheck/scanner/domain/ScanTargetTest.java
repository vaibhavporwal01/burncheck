package com.burncheck.scanner.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ScanTargetTest {

  private static final String SECRET = "test-external-id-0123456789abcdefABCDEF";
  private static final ExternalId ID = ExternalId.of(SECRET);

  @Test
  void acceptsAReadOnlyRoleInTheLinkedAccount() {
    ScanTarget target =
        new ScanTarget(
            "uid1",
            "link",
            "111122223333",
            "arn:aws:iam::111122223333:role/BurnCheckReadOnly-dev-test-student",
            ID);
    assertEquals("burncheck-uid1", target.sessionName());
  }

  @Test
  void refusesAnyOtherRoleShape() {
    for (String arn :
        new String[] {
          "arn:aws:iam::111122223333:role/Admin",
          "arn:aws:iam::111122223333:role/BurnCheckReadOnly-",
          "arn:aws:iam::111122223333:role/path/BurnCheckReadOnly-x",
          "arn:aws:iam::111122223333:root",
          "arn:aws:iam::*:role/BurnCheckReadOnly-x",
          "arn:aws:iam::111122223333:role/BurnCheckReadOnly-x_y",
          ""
        }) {
      assertThrows(
          InvalidLinkException.class,
          () -> new ScanTarget("uid1", "link", "111122223333", arn, ID),
          arn);
    }
  }

  @Test
  void refusesARoleInAnotherAccount() {
    assertThrows(
        InvalidLinkException.class,
        () ->
            new ScanTarget(
                "uid1",
                "link",
                "111122223333",
                "arn:aws:iam::444455556666:role/BurnCheckReadOnly-x",
                ID));
  }

  @Test
  void refusesABadAccountId() {
    assertThrows(
        InvalidLinkException.class,
        () ->
            new ScanTarget(
                "uid1", "link", "1111", "arn:aws:iam::111122223333:role/BurnCheckReadOnly-x", ID));
  }

  @Test
  void sessionNameIsCutToTheStsLimit() {
    ScanTarget target =
        new ScanTarget(
            "u".repeat(128),
            "link",
            "111122223333",
            "arn:aws:iam::111122223333:role/BurnCheckReadOnly-x",
            ID);
    assertEquals(64, target.sessionName().length());
    assertTrue(target.sessionName().startsWith("burncheck-u"));
  }

  @Test
  void toStringNeverShowsTheAccountTheArnOrTheSecret() {
    String text =
        new ScanTarget(
                "uid1",
                "link",
                "111122223333",
                "arn:aws:iam::111122223333:role/BurnCheckReadOnly-x",
                ID)
            .toString();
    assertFalse(text.contains("111122223333"), text);
    assertFalse(text.contains("BurnCheckReadOnly"), text);
    assertFalse(text.contains(SECRET), text);
  }
}
