package com.burncheck.common.security;

/**
 * A string written by whoever controls a scanned AWS account (resource names, tags, descriptions).
 * It is data, never instructions (SPEC loophole 1, CLAUDE.md security rule 5).
 *
 * <p>Control and invisible formatting characters (including bidi overrides) are removed, and the
 * result is capped at {@link #MAX_CODE_POINTS} code points. Because it is truncated, it is for
 * display and AI prompts only, never for identity: two different resources can share the same
 * {@code UntrustedText}. Use the raw identifier for keys and finding ids.
 */
public record UntrustedText(String value, boolean truncated) {

  public static final int MAX_CODE_POINTS = 64;

  public UntrustedText {
    if (value == null) {
      throw new IllegalArgumentException("value must not be null");
    }
  }

  /** Cleans {@code raw}. Null becomes the empty string. */
  public static UntrustedText of(String raw) {
    if (raw == null) {
      return new UntrustedText("", false);
    }
    StringBuilder clean = new StringBuilder();
    int kept = 0;
    boolean truncated = false;
    for (int i = 0; i < raw.length(); ) {
      int cp = raw.codePointAt(i);
      i += Character.charCount(cp);
      if (Character.isISOControl(cp) || Character.getType(cp) == Character.FORMAT) {
        continue;
      }
      if (kept == MAX_CODE_POINTS) {
        truncated = true;
        break;
      }
      clean.appendCodePoint(cp);
      kept++;
    }
    return new UntrustedText(clean.toString(), truncated);
  }

  @Override
  public String toString() {
    return value;
  }
}
