package com.burncheck.infra;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import software.amazon.awscdk.assertions.Template;

class DsqlStackTest {

  private final Template template = TestApp.template(TestApp.stacks().dsql());

  @Test
  void dsqlClusterIsProtectedFromDeletion() {
    template.hasResourceProperties("AWS::DSQL::Cluster", Map.of("DeletionProtectionEnabled", true));
    template.hasResource(
        "AWS::DSQL::Cluster", Map.of("DeletionPolicy", "Retain", "UpdateReplacePolicy", "Retain"));
  }

  @Test
  void theClusterIsTheOnlyResource() {
    @SuppressWarnings("unchecked")
    Map<String, Map<String, Object>> resources =
        (Map<String, Map<String, Object>>) template.toJSON().get("Resources");
    Set<Object> types =
        resources.values().stream()
            .map(r -> r.get("Type"))
            .filter(type -> !"AWS::CDK::Metadata".equals(type))
            .collect(Collectors.toSet());
    assertEquals(Set.of("AWS::DSQL::Cluster"), types);
  }

  @Test
  void stackHasTerminationProtection() {
    assertTrue(TestApp.stacks().dsql().getTerminationProtection());
  }
}
