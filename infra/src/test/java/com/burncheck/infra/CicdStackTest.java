package com.burncheck.infra;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import software.amazon.awscdk.assertions.Template;

/** SPEC loophole 6: the GitHub OIDC trust must not be broader than one repo's main branch. */
class CicdStackTest {

  private static final String ISSUER = "token.actions.githubusercontent.com";

  private final Template template = TestApp.template(TestApp.stacks().cicd());

  @Test
  void providerIsGitHubWithTheStsAudienceOnly() {
    template.hasResourceProperties(
        "AWS::IAM::OIDCProvider",
        Map.of("Url", "https://" + ISSUER, "ClientIdList", List.of("sts.amazonaws.com")));
  }

  @Test
  void trustRequiresExactAudienceAndExactMainBranchSubject() {
    Map<String, Object> statement = trustStatement();

    assertEquals("sts:AssumeRoleWithWebIdentity", statement.get("Action"));
    // Exactly one condition operator, StringEquals, with exactly these two keys. A StringLike or
    // a missing sub would let other repos or branches in.
    assertEquals(
        Map.of(
            "StringEquals",
            Map.of(
                ISSUER + ":aud",
                "sts.amazonaws.com",
                ISSUER + ":sub",
                "repo:vaibhavporwal01@175123863/burncheck@1456253166:ref:refs/heads/main")),
        statement.get("Condition"));
  }

  @Test
  void subjectHasNoWildcard() {
    assertFalse(trustStatement().get("Condition").toString().contains("*"));
  }

  @Test
  void deployRoleCanOnlyAssumeTheThreeCdkBootstrapRolesOfThisAccountAndRegion() {
    template.resourceCountIs("AWS::IAM::Role", 1);
    template.resourceCountIs("AWS::IAM::Policy", 1);
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> statements =
        (List<Map<String, Object>>)
            ((Map<String, Object>)
                    properties(
                            template.findResources("AWS::IAM::Policy").values().iterator().next())
                        .get("PolicyDocument"))
                .get("Statement");

    assertEquals(1, statements.size());
    assertEquals("sts:AssumeRole", statements.get(0).get("Action"));
    String suffix = "-" + TestApp.ACCOUNT + "-ap-south-1";
    assertEquals(
        List.of(
            "arn:aws:iam::" + TestApp.ACCOUNT + ":role/cdk-hnb659fds-deploy-role" + suffix,
            "arn:aws:iam::" + TestApp.ACCOUNT + ":role/cdk-hnb659fds-file-publishing-role" + suffix,
            "arn:aws:iam::" + TestApp.ACCOUNT + ":role/cdk-hnb659fds-lookup-role" + suffix),
        statements.get(0).get("Resource"));
  }

  @Test
  void deployRoleHasNoManagedPoliciesAndAOneHourSession() {
    Map<String, Object> role =
        properties(template.findResources("AWS::IAM::Role").values().iterator().next());
    assertFalse(role.containsKey("ManagedPolicyArns"));
    assertEquals(3600, role.get("MaxSessionDuration"));
    assertEquals("burncheck-dev-github-deploy", role.get("RoleName"));
  }

  @SuppressWarnings("unchecked")
  private Map<String, Object> trustStatement() {
    Map<String, Object> role =
        properties(template.findResources("AWS::IAM::Role").values().iterator().next());
    List<Map<String, Object>> statements =
        (List<Map<String, Object>>)
            ((Map<String, Object>) role.get("AssumeRolePolicyDocument")).get("Statement");
    assertEquals(1, statements.size());
    return statements.get(0);
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> properties(Map<String, Object> resource) {
    return (Map<String, Object>) resource.getOrDefault("Properties", Map.of());
  }
}
