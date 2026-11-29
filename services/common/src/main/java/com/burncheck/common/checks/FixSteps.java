package com.burncheck.common.checks;

import java.util.List;

/**
 * Curated fix steps for one check (SPEC loophole 13: fix text and commands come only from these
 * templates, never from the AI). Placeholders are filled per finding: {@code <region>} from its
 * region, {@code <name>} from its cleaned display name, and any other {@code <kebab-case>} from the
 * evidence key in camelCase ({@code <instance-id>} from {@code instanceId}). Resource names are
 * never evidence, so they always go through the display name's cleaning. CLI commands change the
 * student's account, so clients label them "review before running".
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
