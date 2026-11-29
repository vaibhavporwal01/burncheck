package com.burncheck.common.checks;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Something a check knowingly does not look at, shown with the scan results so a clean result is
 * not read as "all clear" for it. Unlike a coverage gap (a read that failed in this scan), a note
 * is a known limit of the check itself and does not make the scan PARTIAL.
 *
 * @param id stable kebab-case id, stored on the scan
 * @param checkId the check it qualifies
 * @param text plain English written by us, never AWS data
 */
public record CoverageNote(String id, String checkId, String text) {

  private static final Pattern ID = Pattern.compile("^[a-z0-9]+(-[a-z0-9]+)*$");

  public CoverageNote {
    Objects.requireNonNull(id);
    Objects.requireNonNull(checkId);
    Objects.requireNonNull(text);
    if (!ID.matcher(id).matches()) {
      throw new IllegalArgumentException("note id must be kebab-case: " + id);
    }
    if (text.isBlank()) {
      throw new IllegalArgumentException(id + ": a note needs text");
    }
  }
}
