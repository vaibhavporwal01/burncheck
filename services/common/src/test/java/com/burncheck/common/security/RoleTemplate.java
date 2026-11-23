package com.burncheck.common.security;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.yaml.snakeyaml.Yaml;

/** Reads templates/burncheck-readonly.yaml for the tests that must agree with it. */
public final class RoleTemplate {

  /** Gradle runs tests from the module directory (services/common). */
  static final Path REPO_ROOT = Path.of("..", "..");

  static final Path TEMPLATE = REPO_ROOT.resolve("templates/burncheck-readonly.yaml");

  private RoleTemplate() {}

  /** The whole template as parsed YAML. */
  public static Map<String, Object> load() throws IOException {
    return map(new Yaml().load(Files.readString(TEMPLATE)));
  }

  /** The actions of the role's one inline policy statement. */
  public static List<String> actions() throws IOException {
    Map<String, Object> role =
        map(map(map(map(load().get("Resources")).get("ReadOnlyRole")).get("Properties")));
    List<Object> policies = list(role.get("Policies"));
    List<Object> statements =
        list(map(map(policies.get(0)).get("PolicyDocument")).get("Statement"));
    @SuppressWarnings("unchecked")
    List<String> actions = (List<String>) map(statements.get(0)).get("Action");
    return List.copyOf(actions);
  }

  @SuppressWarnings("unchecked")
  static Map<String, Object> map(Object value) {
    return (Map<String, Object>) value;
  }

  @SuppressWarnings("unchecked")
  static List<Object> list(Object value) {
    return (List<Object>) value;
  }
}
