package com.burncheck.common.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

/**
 * The allowlist test for the student role (CLAUDE.md security rule 1).
 *
 * <p>templates/burncheck-readonly.yaml is the only thing BurnCheck ever asks a student to create in
 * their account. This test fails if its permissions differ from the list in SPEC "Security design
 * baseline" in either direction, or if the role could be assumed by anything other than our scanner
 * role with the link's ExternalId. A new permission therefore needs a SPEC change and a template
 * change in the same commit, which is the point: stop and ask.
 */
class ReadOnlyRoleTemplateTest {

  /** Gradle runs tests from the module directory (services/common). */
  private static final Path REPO_ROOT = Path.of("..", "..");

  private static final Path TEMPLATE = REPO_ROOT.resolve("templates/burncheck-readonly.yaml");
  private static final Path SPEC = REPO_ROOT.resolve("docs/SPEC.md");

  private static final Pattern READ_ONLY_ACTION =
      Pattern.compile("^[a-z0-9-]+:(List|Describe|Get|View)[A-Za-z]*$");
  private static final Pattern SPEC_ACTION = Pattern.compile("`([a-z0-9-]+:[A-Za-z]+)`");
  private static final Pattern SPEC_COUNT = Pattern.compile("\\((\\d+);");

  private static Map<String, Object> template;
  private static Map<String, Object> role;
  private static Map<String, Object> statement;
  private static List<String> templateActions;

  @BeforeAll
  static void readTemplate() throws IOException {
    template = map(new Yaml().load(Files.readString(TEMPLATE)));
    Map<String, Object> resource = map(map(template.get("Resources")).get("ReadOnlyRole"));
    assertEquals("AWS::IAM::Role", resource.get("Type"));
    role = map(resource.get("Properties"));
    List<Object> policies = list(role.get("Policies"));
    assertEquals(1, policies.size(), "exactly one inline policy");
    List<Object> statements =
        list(map(map(policies.get(0)).get("PolicyDocument")).get("Statement"));
    assertEquals(1, statements.size(), "exactly one statement");
    statement = map(statements.get(0));
    templateActions = strings(statement.get("Action"));
  }

  @Test
  void grantsExactlyTheSpecAllowlist() throws IOException {
    List<String> spec = specActions();
    assertEquals(new TreeSet<>(spec), new TreeSet<>(templateActions));
    assertEquals(
        templateActions.size(), new HashSet<>(templateActions).size(), "no duplicate actions");
  }

  @Test
  void specCountMatchesItsOwnList() throws IOException {
    Matcher declared = SPEC_COUNT.matcher(specLine());
    assertTrue(declared.find(), "SPEC states the number of actions");
    assertEquals(Integer.parseInt(declared.group(1)), specActions().size());
  }

  @Test
  void hasNoWildcardsAndOnlyReadStyleActions() {
    for (String action : templateActions) {
      assertFalse(action.contains("*"), action);
      assertTrue(READ_ONLY_ACTION.matcher(action).matches(), action + " is not a read action");
    }
  }

  @Test
  void theOneStatementIsAPlainAllow() {
    assertEquals("Allow", statement.get("Effect"));
    assertEquals(Set.of("Sid", "Effect", "Action", "Resource"), statement.keySet());
  }

  @Test
  void theRoleIsTheOnlyResourceAndHasNoManagedPolicies() {
    assertEquals(Set.of("ReadOnlyRole"), map(template.get("Resources")).keySet());
    assertFalse(role.containsKey("ManagedPolicyArns"), "no managed policies");
    assertFalse(role.containsKey("PermissionsBoundary"));
  }

  @Test
  void trustsOnlyTheScannerRoleAndRequiresTheExternalId() {
    List<Object> trust = list(map(role.get("AssumeRolePolicyDocument")).get("Statement"));
    assertEquals(1, trust.size(), "exactly one trust statement");
    Map<String, Object> only = map(trust.get(0));

    assertEquals("Allow", only.get("Effect"));
    assertEquals("sts:AssumeRole", only.get("Action"));
    // One exact role ARN, never an account root or a wildcard.
    assertEquals(Map.of("AWS", Map.of("Ref", "BurnCheckScannerRoleArn")), only.get("Principal"));
    assertEquals(
        Map.of("StringEquals", Map.of("sts:ExternalId", Map.of("Ref", "ExternalId"))),
        only.get("Condition"));
    assertEquals(Set.of("Effect", "Principal", "Action", "Condition"), only.keySet());
  }

  @Test
  void parametersKeepTheExternalIdLongAndTheScannerArnARole() {
    Map<String, Object> parameters = map(template.get("Parameters"));
    Map<String, Object> externalId = map(parameters.get("ExternalId"));
    assertTrue(((Number) externalId.get("MinLength")).intValue() >= 32, "ExternalId is 32+ chars");

    String arnPattern =
        (String) map(parameters.get("BurnCheckScannerRoleArn")).get("AllowedPattern");
    assertTrue("arn:aws:iam::111122223333:role/burncheck-dev-scanner".matches(arnPattern));
    assertFalse("arn:aws:iam::111122223333:root".matches(arnPattern), "an account root is refused");
    assertFalse("*".matches(arnPattern), "a wildcard principal is refused");
  }

  @Test
  void roleNameCarriesTheLinkSuffix() {
    assertEquals(Map.of("Fn::Sub", "BurnCheckReadOnly-${LinkSuffix}"), role.get("RoleName"));
  }

  private static String specLine() throws IOException {
    return Files.readAllLines(SPEC).stream()
        .filter(line -> line.startsWith("Read-only policy actions ("))
        .findFirst()
        .orElseThrow(() -> new AssertionError("SPEC 'Read-only policy actions' line not found"));
  }

  private static List<String> specActions() throws IOException {
    List<String> actions = new ArrayList<>();
    Matcher matcher = SPEC_ACTION.matcher(specLine());
    while (matcher.find()) {
      actions.add(matcher.group(1));
    }
    return actions;
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> map(Object value) {
    return (Map<String, Object>) value;
  }

  @SuppressWarnings("unchecked")
  private static List<Object> list(Object value) {
    return (List<Object>) value;
  }

  @SuppressWarnings("unchecked")
  private static List<String> strings(Object value) {
    return (List<String>) value;
  }
}
