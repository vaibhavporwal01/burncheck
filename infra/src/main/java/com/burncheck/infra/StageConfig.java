package com.burncheck.infra;

import java.nio.file.Path;
import software.amazon.awscdk.Environment;

/**
 * Everything that differs between stages. Nothing here is secret, and the AWS account id is never
 * written in code: it comes from the credentials used to run cdk.
 *
 * @param stage short stage name used in every resource name, e.g. "dev"
 * @param account the AWS account to deploy into
 * @param region the AWS region (see docs/DECISIONS.md for why ap-south-1)
 * @param githubRepo "owner/repo" allowed to assume the deploy role
 * @param monthlyBudgetUsd the AWS Budget limit, credits excluded
 * @param webOrigin the only browser origin the HTTP API accepts through CORS
 * @param scannerMaxConcurrency cap on concurrent scanner invocations from the scan queue
 */
public record StageConfig(
    String stage,
    String account,
    String region,
    String githubRepo,
    int monthlyBudgetUsd,
    String webOrigin,
    int scannerMaxConcurrency) {

  public static final String REGION = "ap-south-1";
  public static final String GITHUB_REPO = "vaibhavporwal01/burncheck";

  /**
   * GitHub's immutable OIDC subject prefix for {@link #GITHUB_REPO}: owner and repo with their
   * numeric ids, so a re-created repo or account with the same name cannot match. The repo has
   * {@code use_immutable_subject: true}; check with {@code gh api
   * repos/vaibhavporwal01/burncheck/actions/oidc/customization/sub} (DECISIONS #45).
   */
  public static final String GITHUB_SUBJECT_PREFIX =
      "repo:vaibhavporwal01@175123863/burncheck@1456253166";

  public static StageConfig dev(String account) {
    return new StageConfig("dev", account, REGION, GITHUB_REPO, 50, "http://localhost:3000", 2);
  }

  public Environment environment() {
    return Environment.builder().account(account).region(region).build();
  }

  /** Prefix for resource names: "burncheck-dev". */
  public String prefix() {
    return "burncheck-" + stage;
  }

  /** Name of a resource in this stage: "burncheck-dev-scanner". */
  public String name(String suffix) {
    return prefix() + "-" + suffix;
  }

  /** Name of an SSM parameter in this stage: "/burncheck/dev/kill-switch/scanner". */
  public String parameterName(String path) {
    return "/burncheck/" + stage + "/" + path;
  }

  /** Path of a service's Lambda package, staged by the Gradle task stageLambdaZips. */
  public static String lambdaAsset(String service) {
    String dir = System.getProperty("burncheck.lambdaAssets");
    if (dir == null || dir.isBlank()) {
      throw new IllegalStateException(
          "burncheck.lambdaAssets is not set. Run the CDK app through Gradle (:infra:run).");
    }
    return Path.of(dir, service + "-lambda.zip").toString();
  }
}
