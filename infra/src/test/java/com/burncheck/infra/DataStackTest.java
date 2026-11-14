package com.burncheck.infra;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import software.amazon.awscdk.assertions.Template;

class DataStackTest {

  private final Template template = TestApp.template(TestApp.stacks().data());

  @Test
  void dsqlClusterIsProtectedFromDeletion() {
    template.hasResourceProperties("AWS::DSQL::Cluster", Map.of("DeletionProtectionEnabled", true));
    template.hasResource(
        "AWS::DSQL::Cluster", Map.of("DeletionPolicy", "Retain", "UpdateReplacePolicy", "Retain"));
  }

  @Test
  void theThreeTablesExistAndNoOthers() {
    assertEquals(
        Set.of("burncheck-dev-idempotency", "burncheck-dev-quotas", "burncheck-dev-ai-cache"),
        tables().values().stream().map(p -> p.get("TableName")).collect(Collectors.toSet()));
  }

  @Test
  void everyTableHasTtlEnabledAndIsOnDemand() {
    tables()
        .forEach((id, properties) -> {
          @SuppressWarnings("unchecked")
          Map<String, Object> ttl = (Map<String, Object>) properties.get("TimeToLiveSpecification");
          assertEquals(true, ttl.get("Enabled"), id + " must have TTL enabled");
          assertEquals("PAY_PER_REQUEST", properties.get("BillingMode"), id);
        });
  }

  @SuppressWarnings("unchecked")
  private Map<String, Map<String, Object>> tables() {
    return template.findResources("AWS::DynamoDB::Table").entrySet().stream()
        .collect(
            Collectors.toMap(
                Map.Entry::getKey, e -> (Map<String, Object>) e.getValue().get("Properties")));
  }
}
