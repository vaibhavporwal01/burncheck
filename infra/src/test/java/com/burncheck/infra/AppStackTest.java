package com.burncheck.infra;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import software.amazon.awscdk.assertions.Match;
import software.amazon.awscdk.assertions.Template;

class AppStackTest {

  private static final ObjectMapper JSON = new ObjectMapper();

  private final Template template = TestApp.template(TestApp.stacks().app());

  @Test
  void fiveFunctionsEachWithItsOwnRolePlusTheSchedulerRole() {
    template.resourceCountIs("AWS::Lambda::Function", 5);
    // One role per function, and one that lets EventBridge Scheduler invoke the FX job.
    template.resourceCountIs("AWS::IAM::Role", 6);
    assertEquals(
        Set.of(
            "burncheck-dev-api",
            "burncheck-dev-ws",
            "burncheck-dev-ai",
            "burncheck-dev-notifier",
            "burncheck-dev-fx"),
        template.findResources("AWS::Lambda::Function").values().stream()
            .map(f -> (String) properties(f).get("FunctionName"))
            .collect(Collectors.toSet()));
  }

  @Test
  void httpApiRoutesOnlyV1AndAllowsOnlyTheWebOrigin() {
    template.hasResourceProperties(
        "AWS::ApiGatewayV2::Api",
        Map.of(
            "ProtocolType",
            "HTTP",
            "CorsConfiguration",
            Match.objectLike(Map.of("AllowOrigins", List.of("http://localhost:3000")))));
    assertEquals(
        Set.of("ANY /v1/{proxy+}", "$connect", "$disconnect", "$default"),
        template.findResources("AWS::ApiGatewayV2::Route").values().stream()
            .map(r -> (String) properties(r).get("RouteKey"))
            .collect(Collectors.toSet()));
  }

  @Test
  void bothApisAreThrottled() {
    template.resourceCountIs("AWS::ApiGatewayV2::Stage", 2);
    template
        .findResources("AWS::ApiGatewayV2::Stage")
        .forEach((id, stage) -> {
          String settings = json(properties(stage));
          assertTrue(settings.contains("\"ThrottlingRateLimit\":20"), id + ": " + settings);
          assertTrue(settings.contains("\"ThrottlingBurstLimit\":40"), id + ": " + settings);
        });
  }

  @Test
  void everyIntegrationTargetsALiveAliasNotLatest() {
    Set<String> aliasIds = template.findResources("AWS::Lambda::Alias").keySet();
    assertEquals(5, aliasIds.size(), "one live alias per function");
    template
        .findResources("AWS::ApiGatewayV2::Integration")
        .forEach((id, integration) -> {
          String uri = json(properties(integration).get("IntegrationUri"));
          assertTrue(
              aliasIds.stream().anyMatch(uri::contains), id + " must invoke a live alias: " + uri);
        });
  }

  @Test
  void eachSecretIsReadableByExactlyOneFunctionAndByExactName() {
    List<Map<String, Object>> ssmStatements =
        allowStatements().stream().filter(s -> json(s.get("Action")).contains("ssm:")).toList();

    assertEquals(2, ssmStatements.size());
    for (Map<String, Object> statement : ssmStatements) {
      assertEquals("ssm:GetParameter", statement.get("Action"));
      assertFalse(json(statement.get("Resource")).contains("*"), "no wildcard on a secret");
    }
    assertEquals(
        Set.of("ReadGroqApiKey", "ReadFirebaseServiceAccount"),
        ssmStatements.stream().map(s -> (String) s.get("Sid")).collect(Collectors.toSet()));
    assertTrue(
        json(ssmStatements).contains("parameter/burncheck/dev/groq/api-key")
            && json(ssmStatements).contains("parameter/burncheck/dev/firebase/service-account"));
  }

  @Test
  void noFunctionHereCanCallStsOrUseAWildcardAction() {
    for (Map<String, Object> statement : allowStatements()) {
      String actions = json(statement.get("Action"));
      assertFalse(actions.contains("sts:"), "only the scanner may call STS: " + actions);
      assertFalse(actions.contains("*"), "wildcard action: " + actions);
    }
  }

  @Test
  void theFxJobCanOnlyCacheTheRateOnTheReferenceTable() {
    Map<String, String> grants = new java.util.TreeMap<>();
    for (Map<String, Object> statement : allowStatements("FxRole")) {
      for (String action : actions(statement)) {
        if (!action.startsWith("logs:")) {
          grants.put(action, json(statement.get("Resource")));
        }
      }
    }
    assertEquals(
        Set.of("dynamodb:GetItem", "dynamodb:PutItem", "dynamodb:UpdateItem"), grants.keySet());
    grants
        .values()
        .forEach(r ->
            assertEquals(
                "\"arn:aws:dynamodb:ap-south-1:"
                    + TestApp.ACCOUNT
                    + ":table/burncheck-dev-reference\"",
                r));
  }

  @Test
  void theFxJobRunsDailyOnItsAliasAndAlertsOnFailure() {
    template.hasResourceProperties(
        "AWS::Scheduler::Schedule",
        Map.of(
            "Name", "burncheck-dev-fx-daily",
            "ScheduleExpression", "cron(30 16 * * ? *)",
            "ScheduleExpressionTimezone", "Etc/UTC"));
    String fxAlias =
        template.findResources("AWS::Lambda::Alias").keySet().stream()
            .filter(id -> id.startsWith("Fx"))
            .findFirst()
            .orElseThrow();
    assertTrue(json(template.findResources("AWS::Scheduler::Schedule")).contains(fxAlias));
    template.hasResourceProperties(
        "AWS::CloudWatch::Alarm",
        Map.of("AlarmName", "burncheck-dev-fx-job-failed", "MetricName", "Errors", "Threshold", 0));
    template.hasResourceProperties(
        "AWS::Lambda::Function",
        Map.of(
            "FunctionName", "burncheck-dev-fx",
            "Handler", "com.burncheck.api.entry.lambda.FxJobHandler::handleRequest",
            "Environment",
                Map.of(
                    "Variables",
                    Map.of("STAGE", "dev", "REFERENCE_TABLE", "burncheck-dev-reference"))));
  }

  private List<Map<String, Object>> allowStatements() {
    return allowStatements("");
  }

  @SuppressWarnings("unchecked")
  private static List<String> actions(Map<String, Object> statement) {
    Object action = statement.get("Action");
    return action instanceof String single ? List.of(single) : (List<String>) action;
  }

  /** Allow statements of policies attached to roles whose logical id starts with a prefix. */
  @SuppressWarnings("unchecked")
  private List<Map<String, Object>> allowStatements(String rolePrefix) {
    List<Map<String, Object>> statements = new ArrayList<>();
    for (Map<String, Object> policy : template.findResources("AWS::IAM::Policy").values()) {
      List<Map<String, Object>> roles =
          (List<Map<String, Object>>) properties(policy).getOrDefault("Roles", List.of());
      if (roles.stream().noneMatch(r -> String.valueOf(r.get("Ref")).startsWith(rolePrefix))) {
        continue;
      }
      Map<String, Object> document = (Map<String, Object>) properties(policy).get("PolicyDocument");
      for (Map<String, Object> statement : (List<Map<String, Object>>) document.get("Statement")) {
        if ("Allow".equals(statement.get("Effect"))) {
          statements.add(statement);
        }
      }
    }
    return statements;
  }

  private static String json(Object value) {
    try {
      return JSON.writeValueAsString(value);
    } catch (JsonProcessingException e) {
      throw new IllegalStateException(e);
    }
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> properties(Map<String, Object> resource) {
    return (Map<String, Object>) resource.getOrDefault("Properties", Map.of());
  }
}
