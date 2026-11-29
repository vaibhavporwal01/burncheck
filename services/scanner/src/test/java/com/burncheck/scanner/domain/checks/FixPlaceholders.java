package com.burncheck.scanner.domain.checks;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.burncheck.common.checks.CheckRegistry;
import com.burncheck.common.checks.FixSteps;
import com.burncheck.scanner.domain.Finding;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Asserts that every placeholder in a finding's fix steps can be filled (FixSteps): {@code
 * <region>}, {@code <name>}, or an evidence key ({@code <instance-id>} from {@code instanceId}).
 */
final class FixPlaceholders {

  private static final Pattern PLACEHOLDER = Pattern.compile("<([a-z0-9]+(?:-[a-z0-9]+)*)>");

  private FixPlaceholders() {}

  static void assertResolvable(Finding finding) {
    FixSteps fix = CheckRegistry.byId(finding.checkId()).orElseThrow().fix();
    List<String> text = new ArrayList<>(fix.console());
    text.addAll(fix.cli());
    for (String line : text) {
      Matcher m = PLACEHOLDER.matcher(line);
      while (m.find()) {
        String name = m.group(1);
        boolean ok =
            name.equals("region")
                || name.equals("name")
                || finding.evidence().containsKey(camel(name));
        assertTrue(ok, finding.checkId() + ": <" + name + "> has no evidence key " + camel(name));
      }
    }
  }

  static void assertResolvable(List<Finding> findings) {
    findings.forEach(FixPlaceholders::assertResolvable);
  }

  private static String camel(String kebab) {
    StringBuilder out = new StringBuilder();
    boolean up = false;
    for (char c : kebab.toCharArray()) {
      if (c == '-') {
        up = true;
      } else {
        out.append(up ? Character.toUpperCase(c) : c);
        up = false;
      }
    }
    return out.toString();
  }
}
