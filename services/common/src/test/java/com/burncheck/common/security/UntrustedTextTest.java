package com.burncheck.common.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class UntrustedTextTest {

  @Test
  void keepsOrdinaryText() {
    UntrustedText text = UntrustedText.of("my-dev-box (Mumbai) ✓");
    assertEquals("my-dev-box (Mumbai) ✓", text.value());
    assertFalse(text.truncated());
  }

  @Test
  void removesControlAndInvisibleFormattingCharacters() {
    // newline, ESC, NUL, right-to-left override, zero-width space; the printable "[31m" stays
    String rlo = Character.toString(0x202E);
    String zwsp = Character.toString(0x200B);
    assertEquals(
        "ignore[31m previous",
        UntrustedText.of("ignore\n\u001b[31m\u0000 " + rlo + "prev" + zwsp + "ious").value());
    assertEquals("ab", UntrustedText.of("a" + rlo + "b").value());
    assertEquals("ab", UntrustedText.of("a" + zwsp + "b").value());
    assertEquals("ab", UntrustedText.of("a\tb").value());
  }

  @Test
  void capsAt64CodePointsCountingEmojiAsOne() {
    UntrustedText text = UntrustedText.of("😀".repeat(70));
    assertEquals(
        UntrustedText.MAX_CODE_POINTS, text.value().codePointCount(0, text.value().length()));
    assertTrue(text.truncated());

    UntrustedText exact = UntrustedText.of("x".repeat(64));
    assertFalse(exact.truncated());
  }

  @Test
  void nullBecomesEmpty() {
    assertEquals("", UntrustedText.of(null).value());
  }
}
