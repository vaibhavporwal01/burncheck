package com.burncheck.infra;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import software.amazon.awscdk.Stack;

/** Rules that hold for every resource in every stack, whichever stack it ends up in. */
class GlobalGuardsTest {

  /** Env var names that suggest a secret value was put in the function configuration. */
  private static final Pattern SECRET_LIKE =
      Pattern.compile(".*(SECRET|TOKEN|PASSWORD|CREDENTIALS?|_KEY)$", Pattern.CASE_INSENSITIVE);

  @Test
  void secretsManagerIsNeverUsed() {
    forEachResource((where, resource) ->
        assertFalse(
            type(resource).startsWith("AWS::SecretsManager::"),
            where + ": secrets belong in SSM Parameter Store SecureString"));
  }

  @Test
  void noSecureStringOrSecretValueIsDefinedInATemplate() {
    forEachResource((where, resource) -> {
      if (type(resource).equals("AWS::SSM::Parameter")) {
        assertEquals(
            "String",
            properties(resource).get("Type"),
            where + ": only plain String parameters may be created by CDK");
      }
    });
  }

  @Test
  void everyLambdaUsesSnapStartOnJava21WithoutAVpcOrReservedConcurrency() {
    forEachResource((where, resource) -> {
      if (!type(resource).equals("AWS::Lambda::Function")) {
        return;
      }
      Map<String, Object> properties = properties(resource);
      assertEquals("java21", properties.get("Runtime"), where);
      assertEquals(Map.of("ApplyOn", "PublishedVersions"), properties.get("SnapStart"), where);
      assertFalse(properties.containsKey("VpcConfig"), where + ": no Lambda in a VPC");
      assertFalse(
          properties.containsKey("ReservedConcurrentExecutions"),
          where + ": no reserved concurrency (new accounts may have only 10 in total)");
      assertNotNull(properties.get("LoggingConfig"), where + ": needs its own log group");
    });
  }

  @Test
  void everyLogGroupHasRetentionSet() {
    forEachResource((where, resource) -> {
      if (type(resource).equals("AWS::Logs::LogGroup")) {
        assertNotNull(properties(resource).get("RetentionInDays"), where);
      }
    });
  }

  @Test
  void noLambdaEnvironmentVariableLooksLikeASecret() {
    forEachResource((where, resource) -> {
      if (!type(resource).equals("AWS::Lambda::Function")) {
        return;
      }
      Object environment = properties(resource).get("Environment");
      if (environment == null) {
        return;
      }
      @SuppressWarnings("unchecked")
      Map<String, Object> variables =
          (Map<String, Object>) ((Map<String, Object>) environment).get("Variables");
      variables
          .keySet()
          .forEach(name ->
              assertFalse(
                  SECRET_LIKE.matcher(name).matches(),
                  where + ": env var " + name + " looks like a secret"));
    });
  }

  @Test
  void secretLikePatternCatchesTheObviousNames() {
    assertTrue(SECRET_LIKE.matcher("GROQ_API_KEY").matches());
    assertTrue(SECRET_LIKE.matcher("FIREBASE_TOKEN").matches());
    assertFalse(SECRET_LIKE.matcher("GROQ_API_KEY_PARAMETER").matches());
  }

  /**
   * DynamoDB grants list explicit actions on named tables (docs/adr/0004): no {@code dynamodb:*} or
   * other action wildcard, no {@code Resource: "*"}, and {@code Scan} only on the users table (the
   * admin user list).
   */
  @Test
  void dynamoDbGrantsAreExplicitAndScanOnlyTouchesUsers() {
    forEachResource((where, resource) -> {
      if (!type(resource).equals("AWS::IAM::Policy") && !type(resource).equals("AWS::IAM::Role")) {
        return;
      }
      for (Map<String, Object> statement : allowStatements(resource)) {
        List<String> actions = strings(statement.get("Action"));
        List<String> dynamo = actions.stream().filter(a -> a.startsWith("dynamodb:")).toList();
        if (dynamo.isEmpty()) {
          continue;
        }
        String resources = String.valueOf(statement.get("Resource"));
        dynamo.forEach(action -> assertFalse(action.contains("*"), where + ": " + action));
        assertFalse(resources.equals("*"), where + ": DynamoDB grant on Resource *");
        if (dynamo.contains("dynamodb:Scan")) {
          assertTrue(
              resources.contains("Users")
                  && !resources.matches(
                      "(?s).*(Links|Scans|Findings|" + "History|Records|Reference|Connections).*"),
              where + ": dynamodb:Scan is allowed on the users table only");
        }
      }
    });
  }

  @Test
  void auroraDsqlIsNotUsedAnywhere() {
    forEachResource((where, resource) ->
        assertFalse(type(resource).startsWith("AWS::DSQL::"), where + ": DynamoDB replaced DSQL"));
  }

  /** Allow statements of an inline policy or of a role's inline policies. */
  @SuppressWarnings("unchecked")
  private static List<Map<String, Object>> allowStatements(Map<String, Object> resource) {
    List<Map<String, Object>> documents = new ArrayList<>();
    Map<String, Object> properties = properties(resource);
    if (properties.get("PolicyDocument") instanceof Map<?, ?> document) {
      documents.add((Map<String, Object>) document);
    }
    for (Object policy : (List<Object>) properties.getOrDefault("Policies", List.of())) {
      documents.add((Map<String, Object>) ((Map<String, Object>) policy).get("PolicyDocument"));
    }
    List<Map<String, Object>> statements = new ArrayList<>();
    for (Map<String, Object> document : documents) {
      for (Object statement : (List<Object>) document.getOrDefault("Statement", List.of())) {
        Map<String, Object> s = (Map<String, Object>) statement;
        if ("Allow".equals(s.get("Effect"))) {
          statements.add(s);
        }
      }
    }
    return statements;
  }

  private static List<String> strings(Object value) {
    if (value instanceof String single) {
      return List.of(single);
    }
    if (value instanceof List<?> list) {
      return list.stream().map(String::valueOf).toList();
    }
    return List.of();
  }

  private interface ResourceCheck {
    void accept(String where, Map<String, Object> resource);
  }

  private static void forEachResource(ResourceCheck check) {
    for (Stack stack : TestApp.allStacks()) {
      @SuppressWarnings("unchecked")
      Map<String, Map<String, Object>> resources =
          (Map<String, Map<String, Object>>)
              TestApp.template(stack).toJSON().getOrDefault("Resources", Map.of());
      resources.forEach((id, resource) -> check.accept(stack.getStackName() + "/" + id, resource));
    }
  }

  private static String type(Map<String, Object> resource) {
    return (String) resource.get("Type");
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> properties(Map<String, Object> resource) {
    return (Map<String, Object>) resource.getOrDefault("Properties", Map.of());
  }
}
