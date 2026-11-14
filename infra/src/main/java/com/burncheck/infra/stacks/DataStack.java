package com.burncheck.infra.stacks;

import com.burncheck.infra.StageConfig;
import java.util.List;
import software.amazon.awscdk.CfnTag;
import software.amazon.awscdk.RemovalPolicy;
import software.amazon.awscdk.Stack;
import software.amazon.awscdk.StackProps;
import software.amazon.awscdk.services.dsql.CfnCluster;
import software.amazon.awscdk.services.dynamodb.Attribute;
import software.amazon.awscdk.services.dynamodb.AttributeType;
import software.amazon.awscdk.services.dynamodb.BillingMode;
import software.amazon.awscdk.services.dynamodb.Table;
import software.constructs.Construct;

/**
 * The data stores: one Aurora DSQL cluster for relational data and three DynamoDB tables for
 * short-lived key-value data. No Lambda gets access here; each grant is added with the code that
 * first uses it.
 */
public final class DataStack extends Stack {

  private final CfnCluster cluster;
  private final Table idempotencyTable;
  private final Table quotasTable;
  private final Table aiCacheTable;

  public DataStack(Construct scope, String id, StackProps props, StageConfig config) {
    super(scope, id, props);

    // DSQL uses IAM auth, so there is no database password to store anywhere.
    this.cluster =
        CfnCluster.Builder.create(this, "Cluster")
            .deletionProtectionEnabled(true)
            .tags(List.of(CfnTag.builder().key("Name").value(config.name("dsql")).build()))
            .build();
    cluster.applyRemovalPolicy(RemovalPolicy.RETAIN);

    // Key and TTL attribute names are the Powertools for AWS Lambda idempotency defaults.
    this.idempotencyTable = table(config, "Idempotency", "idempotency", "id", "expiration");
    this.quotasTable = table(config, "Quotas", "quotas", "pk", "expiresAt");
    this.aiCacheTable = table(config, "AiCache", "ai-cache", "pk", "expiresAt");
  }

  /** On-demand, single string key, TTL on. Rows expire on their own, so nothing is retained. */
  private Table table(
      StageConfig config, String id, String name, String partitionKey, String ttlAttribute) {
    return Table.Builder.create(this, id)
        .tableName(config.name(name))
        .partitionKey(Attribute.builder().name(partitionKey).type(AttributeType.STRING).build())
        .billingMode(BillingMode.PAY_PER_REQUEST)
        .timeToLiveAttribute(ttlAttribute)
        .removalPolicy(RemovalPolicy.DESTROY)
        .build();
  }

  public CfnCluster cluster() {
    return cluster;
  }

  public Table idempotencyTable() {
    return idempotencyTable;
  }

  public Table quotasTable() {
    return quotasTable;
  }

  public Table aiCacheTable() {
    return aiCacheTable;
  }
}
