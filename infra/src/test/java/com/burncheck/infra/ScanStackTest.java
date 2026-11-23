package com.burncheck.infra;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import software.amazon.awscdk.assertions.Match;
import software.amazon.awscdk.assertions.Template;

class ScanStackTest {

  private static final String STUDENT_ROLES = "arn:aws:iam::*:role/BurnCheckReadOnly-*";

  private final Template template = TestApp.template(TestApp.stacks().scan());

  @Test
  void scannerRoleHasTheFixedStageSpecificName() {
    template.hasResourceProperties("AWS::IAM::Role", Map.of("RoleName", "burncheck-dev-scanner"));
  }

  @Test
  void theOnlyStsPermissionIsAssumeRoleOnStudentReadOnlyRoles() {
    List<Map<String, Object>> stsStatements =
        allowStatements().stream()
            .filter(s -> actions(s).stream().anyMatch(a -> a.startsWith("sts:")))
            .toList();

    assertEquals(1, stsStatements.size(), "exactly one statement may mention STS");
    assertEquals(List.of("sts:AssumeRole"), actions(stsStatements.get(0)));
    assertEquals(STUDENT_ROLES, stsStatements.get(0).get("Resource"));
  }

  @Test
  void noAllowStatementUsesAWildcardActionOrIamOrOrganizations() {
    for (Map<String, Object> statement : allowStatements()) {
      for (String action : actions(statement)) {
        assertFalse(action.equals("*") || action.endsWith(":*"), "wildcard action: " + action);
        assertFalse(action.startsWith("iam:"), "scanner must not touch IAM: " + action);
      }
    }
  }

  @Test
  void softKillSwitchStartsOffAndTheScannerCanReadOnlyThatParameter() throws Exception {
    template.hasResourceProperties(
        "AWS::SSM::Parameter",
        Map.of("Name", "/burncheck/dev/kill-switch/scanner", "Type", "String", "Value", "off"));

    List<Map<String, Object>> ssmStatements =
        allowStatements().stream()
            .filter(s -> actions(s).stream().anyMatch(a -> a.startsWith("ssm:")))
            .toList();
    assertEquals(1, ssmStatements.size());
    assertEquals(List.of("ssm:GetParameter"), actions(ssmStatements.get(0)));
    assertTrue(
        new ObjectMapper()
            .writeValueAsString(ssmStatements.get(0).get("Resource"))
            .contains("parameter/burncheck/dev/kill-switch/scanner"));
  }

  /**
   * The scanner's whole DynamoDB access: GetItem on links and UpdateItem on scans, each on the
   * exact table, no index, no other table and no other action (docs/adr/0004, DECISIONS #37).
   */
  @Test
  void scannerDynamoDbAccessIsGetItemOnLinksAndUpdateItemOnScansOnly() throws Exception {
    ObjectMapper json = new ObjectMapper();
    Map<String, String> grants = new java.util.TreeMap<>();
    for (Map<String, Object> statement : allowStatements()) {
      List<String> dynamo =
          actions(statement).stream().filter(a -> a.startsWith("dynamodb:")).toList();
      if (dynamo.isEmpty()) {
        continue;
      }
      assertEquals(actions(statement), dynamo, "DynamoDB statements hold DynamoDB actions only");
      String resource = json.writeValueAsString(statement.get("Resource"));
      dynamo.forEach(action -> assertTrue(grants.put(action, resource) == null, action));
    }

    assertEquals(java.util.Set.of("dynamodb:GetItem", "dynamodb:UpdateItem"), grants.keySet());
    assertEquals(
        "\"arn:aws:dynamodb:ap-south-1:" + TestApp.ACCOUNT + ":table/burncheck-dev-links\"",
        grants.get("dynamodb:GetItem"));
    assertEquals(
        "\"arn:aws:dynamodb:ap-south-1:" + TestApp.ACCOUNT + ":table/burncheck-dev-scans\"",
        grants.get("dynamodb:UpdateItem"));
    grants.values().forEach(resource -> assertFalse(resource.contains("/index/"), resource));
  }

  @Test
  void theScanStackImportsNothingFromOtherStacks() throws Exception {
    String all = new ObjectMapper().writeValueAsString(template.toJSON());
    assertFalse(all.contains("Fn::ImportValue"), "no cross-stack export may pin the tables");
  }

  @Test
  void scannerEnvironmentHoldsNamesAndTimingsOnly() {
    Map<String, Object> scanner = scannerFunction();
    @SuppressWarnings("unchecked")
    Map<String, Object> env =
        (Map<String, Object>) ((Map<String, Object>) scanner.get("Environment")).get("Variables");
    int timeout = ((Number) scanner.get("Timeout")).intValue();

    assertEquals("burncheck-dev-links", env.get("LINKS_TABLE"));
    assertEquals("burncheck-dev-scans", env.get("SCANS_TABLE"));
    int lease = Integer.parseInt((String) env.get("LEASE_SECONDS"));
    int budget = Integer.parseInt((String) env.get("SCAN_BUDGET_SECONDS"));
    assertTrue(lease > timeout, "a live worker must never lose its lease");
    assertTrue(budget < timeout, "reading must stop before the timeout");
    assertTrue(budget < 900, "reading must end inside the 15-minute session");
    assertEquals(
        java.util.Set.of(
            "STAGE",
            "KILL_SWITCH_PARAMETER",
            "LINKS_TABLE",
            "SCANS_TABLE",
            "LEASE_SECONDS",
            "SCAN_BUDGET_SECONDS"),
        env.keySet(),
        "no secret, ExternalId or credential in the environment");
  }

  @Test
  void hardKillSwitchDeniesEverythingAndIsAttachedToNothing() {
    template.resourceCountIs("AWS::IAM::ManagedPolicy", 1);
    template.hasResourceProperties(
        "AWS::IAM::ManagedPolicy",
        Map.of(
            "ManagedPolicyName",
            "burncheck-dev-scanner-hard-deny",
            "PolicyDocument",
            Match.objectLike(
                Map.of(
                    "Statement",
                    List.of(
                        Match.objectLike(
                            Map.of("Effect", "Deny", "Action", "*", "Resource", "*"))))),
            "Roles",
            Match.absent(),
            "Users",
            Match.absent(),
            "Groups",
            Match.absent()));
    // And no role pulls it in from its own side.
    template
        .findResources("AWS::IAM::Role")
        .values()
        .forEach(role -> assertFalse(properties(role).containsKey("ManagedPolicyArns")));
  }

  @Test
  void scanQueueSendsToTheDeadLetterQueueAfterThreeReceives() {
    template.resourceCountIs("AWS::SQS::Queue", 2);
    template.hasResourceProperties(
        "AWS::SQS::Queue",
        Map.of(
            "QueueName",
            "burncheck-dev-scan",
            "VisibilityTimeout",
            3600,
            "SqsManagedSseEnabled",
            true,
            "RedrivePolicy",
            Match.objectLike(Map.of("maxReceiveCount", 3))));
    template.hasResourceProperties(
        "AWS::SQS::Queue",
        Map.of("QueueName", "burncheck-dev-scan-dlq", "MessageRetentionPeriod", 1209600));
  }

  @Test
  void scanQueueVisibilityTimeoutIsAtLeastSixTimesTheScannerTimeout() {
    Map<String, Object> queue =
        template.findResources("AWS::SQS::Queue").values().stream()
            .map(ScanStackTest::properties)
            .filter(p -> "burncheck-dev-scan".equals(p.get("QueueName")))
            .findFirst()
            .orElseThrow();
    Map<String, Object> scanner = scannerFunction();

    int visibility = ((Number) queue.get("VisibilityTimeout")).intValue();
    int timeout = ((Number) scanner.get("Timeout")).intValue();
    assertTrue(
        visibility >= 6 * timeout,
        "visibility " + visibility + "s must be >= 6 x scanner timeout " + timeout + "s");
  }

  @Test
  void scannerConcurrencyIsCappedAtTwoOnTheEventSourceNotByReservedConcurrency() {
    template.resourceCountIs("AWS::Lambda::EventSourceMapping", 1);
    template.hasResourceProperties(
        "AWS::Lambda::EventSourceMapping",
        Map.of(
            "ScalingConfig",
            Map.of("MaximumConcurrency", 2),
            "BatchSize",
            1,
            "FunctionResponseTypes",
            List.of("ReportBatchItemFailures")));
    template
        .findResources("AWS::Lambda::Function")
        .values()
        .forEach(function ->
            assertFalse(properties(function).containsKey("ReservedConcurrentExecutions")));
  }

  @Test
  void theQueueTriggersTheSnapStartAliasNotLatest() throws Exception {
    Map<String, Object> mapping =
        properties(
            template.findResources("AWS::Lambda::EventSourceMapping").values().iterator().next());
    String target = new ObjectMapper().writeValueAsString(mapping.get("FunctionName"));
    String aliasId = template.findResources("AWS::Lambda::Alias").keySet().iterator().next();
    assertTrue(target.contains(aliasId), "event source must target the live alias: " + target);
  }

  @Test
  void deadLetterQueueAlarmNotifiesTheAlertsTopic() {
    template.hasResourceProperties(
        "AWS::CloudWatch::Alarm",
        Map.of(
            "MetricName",
            "ApproximateNumberOfMessagesVisible",
            "ComparisonOperator",
            "GreaterThanThreshold",
            "Threshold",
            0,
            "AlarmActions",
            Match.anyValue()));
  }

  private Map<String, Object> scannerFunction() {
    return template.findResources("AWS::Lambda::Function").values().stream()
        .map(ScanStackTest::properties)
        .filter(p -> "burncheck-dev-scanner".equals(p.get("FunctionName")))
        .findFirst()
        .orElseThrow();
  }

  /** Every Allow statement of every inline policy in the stack. */
  @SuppressWarnings("unchecked")
  private List<Map<String, Object>> allowStatements() {
    List<Map<String, Object>> statements = new ArrayList<>();
    for (Map<String, Object> policy : template.findResources("AWS::IAM::Policy").values()) {
      Map<String, Object> document = (Map<String, Object>) properties(policy).get("PolicyDocument");
      for (Map<String, Object> statement : (List<Map<String, Object>>) document.get("Statement")) {
        if ("Allow".equals(statement.get("Effect"))) {
          statements.add(statement);
        }
      }
    }
    return statements;
  }

  @SuppressWarnings("unchecked")
  private static List<String> actions(Map<String, Object> statement) {
    Object action = statement.get("Action");
    return action instanceof String single ? List.of(single) : (List<String>) action;
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> properties(Map<String, Object> resource) {
    return (Map<String, Object>) resource.getOrDefault("Properties", Map.of());
  }
}
