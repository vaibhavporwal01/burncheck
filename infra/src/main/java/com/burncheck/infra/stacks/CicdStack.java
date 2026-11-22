package com.burncheck.infra.stacks;

import com.burncheck.infra.StageConfig;
import java.util.List;
import java.util.Map;
import software.amazon.awscdk.CfnOutput;
import software.amazon.awscdk.Duration;
import software.amazon.awscdk.Stack;
import software.amazon.awscdk.StackProps;
import software.amazon.awscdk.services.iam.CfnOIDCProvider;
import software.amazon.awscdk.services.iam.Effect;
import software.amazon.awscdk.services.iam.PolicyStatement;
import software.amazon.awscdk.services.iam.Role;
import software.amazon.awscdk.services.iam.WebIdentityPrincipal;
import software.constructs.Construct;

/**
 * Lets GitHub Actions deploy this stage without any stored AWS key (SPEC loophole 6).
 *
 * <p>The trust policy accepts a token only when both hold: the audience is STS, and the subject is
 * the main branch of our one repository, in GitHub's immutable form with numeric owner and repo
 * ids. Both are exact matches, so no other repo, fork, branch, tag or pull request can assume the
 * role. Prod gets its own role in prompt 16.
 */
public final class CicdStack extends Stack {

  static final String GITHUB_ISSUER = "token.actions.githubusercontent.com";
  static final String STS_AUDIENCE = "sts.amazonaws.com";

  /** The default CDK bootstrap qualifier. */
  private static final String BOOTSTRAP_QUALIFIER = "hnb659fds";

  /**
   * The bootstrap roles the cdk CLI assumes. The CloudFormation execution role is not listed:
   * CloudFormation assumes that one, never the deploy role.
   */
  private static final List<String> BOOTSTRAP_ROLES =
      List.of("deploy-role", "file-publishing-role", "lookup-role");

  private final Role deployRole;

  public CicdStack(Construct scope, String id, StackProps props, StageConfig config) {
    super(scope, id, props);

    CfnOIDCProvider github =
        CfnOIDCProvider.Builder.create(this, "GitHubOidc")
            .url("https://" + GITHUB_ISSUER)
            .clientIdList(List.of(STS_AUDIENCE))
            .build();

    this.deployRole =
        Role.Builder.create(this, "DeployRole")
            .roleName(config.name("github-deploy"))
            .description(
                "Assumed by GitHub Actions on " + config.githubRepo() + " main to run cdk deploy.")
            .maxSessionDuration(Duration.hours(1))
            .assumedBy(
                new WebIdentityPrincipal(
                    github.getAttrArn(),
                    Map.of(
                        "StringEquals",
                        Map.of(
                            GITHUB_ISSUER + ":aud",
                            STS_AUDIENCE,
                            GITHUB_ISSUER + ":sub",
                            StageConfig.GITHUB_SUBJECT_PREFIX + ":ref:refs/heads/main"))))
            .build();

    // The role itself can do one thing: hand off to the CDK bootstrap roles of this account and
    // region. What a deploy may change is decided by those roles, set at bootstrap time.
    deployRole.addToPolicy(
        PolicyStatement.Builder.create()
            .sid("AssumeCdkBootstrapRoles")
            .effect(Effect.ALLOW)
            .actions(List.of("sts:AssumeRole"))
            .resources(
                BOOTSTRAP_ROLES.stream()
                    .map(role ->
                        "arn:aws:iam::"
                            + getAccount()
                            + ":role/cdk-"
                            + BOOTSTRAP_QUALIFIER
                            + "-"
                            + role
                            + "-"
                            + getAccount()
                            + "-"
                            + getRegion())
                    .toList())
            .build());

    CfnOutput.Builder.create(this, "DeployRoleArn")
        .description("Set as the GitHub Actions variable AWS_DEPLOY_ROLE_ARN (not a secret).")
        .value(deployRole.getRoleArn())
        .build();
  }

  public Role deployRole() {
    return deployRole;
  }
}
