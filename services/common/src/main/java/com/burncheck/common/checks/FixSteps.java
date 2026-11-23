package com.burncheck.common.checks;

import java.util.List;

/**
 * Curated fix steps for one check (SPEC loophole 13: fix text and commands come only from these
 * templates, never from the AI). Placeholders such as {@code <instance-id>} are filled from the
 * finding's evidence. CLI commands change the student's account, so clients label them "review
 * before running".
 *
 * @param console ordered console steps
 * @param cli ordered AWS CLI commands; empty when the fix is console-only (e.g. root MFA)
 */
public record FixSteps(List<String> console, List<String> cli) {

  public FixSteps {
    console = List.copyOf(console);
    cli = List.copyOf(cli);
    if (console.isEmpty()) {
      throw new IllegalArgumentException("every fix has console steps");
    }
  }
}
