package com.burncheck.infra;

import com.burncheck.infra.stacks.AppStack;
import com.burncheck.infra.stacks.CicdStack;
import com.burncheck.infra.stacks.DataStack;
import com.burncheck.infra.stacks.DsqlStack;
import com.burncheck.infra.stacks.OpsStack;
import com.burncheck.infra.stacks.ScanStack;
import software.amazon.awscdk.App;
import software.amazon.awscdk.StackProps;
import software.amazon.awscdk.Tags;

/**
 * The CDK app. Run it only through the cdk CLI from infra/ ({@code cdk synth}, {@code cdk diff}).
 * Deploying needs an explicit go-ahead (CLAUDE.md).
 */
public final class BurnCheckApp {

  /** The stacks of one stage, so tests can assert on each. */
  public record Stacks(
      CicdStack cicd, OpsStack ops, DataStack data, DsqlStack dsql, ScanStack scan, AppStack app) {}

  private BurnCheckApp() {}

  public static void main(String[] args) {
    String account = System.getenv("CDK_DEFAULT_ACCOUNT");
    if (account == null || account.isBlank()) {
      throw new IllegalStateException(
          "No AWS account. Run through the cdk CLI with credentials, e.g. --profile burncheck-dev.");
    }
    App app = new App();
    build(app, StageConfig.dev(account));
    app.synth();
  }

  public static Stacks build(App app, StageConfig config) {
    Tags.of(app).add("project", "burncheck");
    Tags.of(app).add("stage", config.stage());

    CicdStack cicd =
        new CicdStack(
            app,
            config.name("cicd"),
            props(config, "BurnCheck " + config.stage() + ": GitHub OIDC provider and deploy role"),
            config);
    OpsStack ops =
        new OpsStack(
            app,
            config.name("ops"),
            props(config, "BurnCheck " + config.stage() + ": budget and alerts topic"),
            config);
    DataStack data =
        new DataStack(
            app,
            config.name("data"),
            StackProps.builder()
                .env(config.environment())
                .description("BurnCheck " + config.stage() + ": DynamoDB tables")
                .terminationProtection(true)
                .build(),
            config);
    // Separate so the tables can deploy while DSQL cluster creation waits on AWS Support.
    DsqlStack dsql =
        new DsqlStack(
            app,
            config.name("dsql"),
            StackProps.builder()
                .env(config.environment())
                .description("BurnCheck " + config.stage() + ": Aurora DSQL cluster")
                .terminationProtection(true)
                .build(),
            config);
    ScanStack scan =
        new ScanStack(
            app,
            config.name("scan"),
            props(
                config, "BurnCheck " + config.stage() + ": scan queue, scanner and kill switches"),
            config,
            ops.alertsTopic());
    AppStack application =
        new AppStack(
            app,
            config.name("app"),
            props(
                config, "BurnCheck " + config.stage() + ": HTTP and WebSocket APIs, AI, notifier"),
            config);
    return new Stacks(cicd, ops, data, dsql, scan, application);
  }

  private static StackProps props(StageConfig config, String description) {
    return StackProps.builder().env(config.environment()).description(description).build();
  }
}
