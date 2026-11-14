package com.burncheck.infra.stacks;

import com.burncheck.infra.StageConfig;
import java.util.List;
import software.amazon.awscdk.CfnTag;
import software.amazon.awscdk.RemovalPolicy;
import software.amazon.awscdk.Stack;
import software.amazon.awscdk.StackProps;
import software.amazon.awscdk.services.dsql.CfnCluster;
import software.constructs.Construct;

/**
 * The Aurora DSQL cluster, on its own.
 *
 * <p>Split from DataStack on 2026-11-14 because AWS refused cluster creation in the dev account
 * until AWS Support enables it (docs/DECISIONS.md #40). Keeping it separate lets the DynamoDB
 * tables deploy without it, and keeps the one resource that is retained on delete in a stack of its
 * own. No Lambda gets access here; the IAM grant arrives with the code that connects.
 */
public final class DsqlStack extends Stack {

  private final CfnCluster cluster;

  public DsqlStack(Construct scope, String id, StackProps props, StageConfig config) {
    super(scope, id, props);

    // DSQL uses IAM auth, so there is no database password to store anywhere.
    this.cluster =
        CfnCluster.Builder.create(this, "Cluster")
            .deletionProtectionEnabled(true)
            .tags(List.of(CfnTag.builder().key("Name").value(config.name("dsql")).build()))
            .build();
    cluster.applyRemovalPolicy(RemovalPolicy.RETAIN);
  }

  public CfnCluster cluster() {
    return cluster;
  }
}
