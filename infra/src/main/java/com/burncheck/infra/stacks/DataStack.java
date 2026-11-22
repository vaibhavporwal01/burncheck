package com.burncheck.infra.stacks;

import com.burncheck.infra.StageConfig;
import com.burncheck.store.TableSpec;
import com.burncheck.store.Tables;
import java.util.LinkedHashMap;
import java.util.Map;
import software.amazon.awscdk.RemovalPolicy;
import software.amazon.awscdk.Stack;
import software.amazon.awscdk.StackProps;
import software.amazon.awscdk.services.dynamodb.Attribute;
import software.amazon.awscdk.services.dynamodb.AttributeType;
import software.amazon.awscdk.services.dynamodb.BillingMode;
import software.amazon.awscdk.services.dynamodb.GlobalSecondaryIndexProps;
import software.amazon.awscdk.services.dynamodb.LocalSecondaryIndexProps;
import software.amazon.awscdk.services.dynamodb.PointInTimeRecoverySpecification;
import software.amazon.awscdk.services.dynamodb.ProjectionType;
import software.amazon.awscdk.services.dynamodb.Table;
import software.amazon.awscdk.services.dynamodb.TableEncryption;
import software.constructs.Construct;

/**
 * Every DynamoDB table, the only database (docs/adr/0004-dynamodb-instead-of-dsql.md).
 *
 * <ul>
 *   <li>User data tables, built from {@link Tables#ALL} in services/store so the repositories and
 *       the tables cannot drift apart: on-demand, point-in-time recovery, AWS-managed KMS
 *       encryption, deletion protection, retained if the stack is deleted, TTL where items expire.
 *   <li>Three short-lived key-value tables (idempotency, quotas, AI cache): TTL only, nothing worth
 *       restoring, so no backups and destroyed with the stack.
 * </ul>
 *
 * <p>No Lambda gets access here; each grant is added with the code that first uses it, with
 * explicit actions on named tables and indexes (DECISIONS #37).
 */
public final class DataStack extends Stack {

  private final Table idempotencyTable;
  private final Table quotasTable;
  private final Table aiCacheTable;
  private final Map<String, Table> userDataTables = new LinkedHashMap<>();

  public DataStack(Construct scope, String id, StackProps props, StageConfig config) {
    super(scope, id, props);

    // Key and TTL attribute names are the Powertools for AWS Lambda idempotency defaults.
    this.idempotencyTable = shortLived(config, "Idempotency", "idempotency", "id", "expiration");
    this.quotasTable = shortLived(config, "Quotas", "quotas", "pk", "expiresAt");
    this.aiCacheTable = shortLived(config, "AiCache", "ai-cache", "pk", "expiresAt");

    for (TableSpec spec : Tables.ALL) {
      userDataTables.put(spec.suffix(), userData(config, spec));
    }
  }

  /** On-demand, single string key, TTL on. Rows expire on their own, so nothing is retained. */
  private Table shortLived(
      StageConfig config, String id, String name, String partitionKey, String ttlAttribute) {
    return Table.Builder.create(this, id)
        .tableName(config.name(name))
        .partitionKey(stringKey(partitionKey))
        .billingMode(BillingMode.PAY_PER_REQUEST)
        .timeToLiveAttribute(ttlAttribute)
        .removalPolicy(RemovalPolicy.DESTROY)
        .build();
  }

  private Table userData(StageConfig config, TableSpec spec) {
    Table.Builder builder =
        Table.Builder.create(this, constructId(spec.suffix()))
            .tableName(config.name(spec.suffix()))
            .partitionKey(stringKey(spec.partitionKey()))
            .billingMode(BillingMode.PAY_PER_REQUEST)
            .pointInTimeRecoverySpecification(
                PointInTimeRecoverySpecification.builder().pointInTimeRecoveryEnabled(true).build())
            .encryption(TableEncryption.AWS_MANAGED)
            .deletionProtection(true)
            .removalPolicy(RemovalPolicy.RETAIN);
    spec.sortKey().ifPresent(key -> builder.sortKey(stringKey(key)));
    spec.ttlAttribute().ifPresent(builder::timeToLiveAttribute);
    Table table = builder.build();

    for (TableSpec.Index index : spec.globalIndexes()) {
      GlobalSecondaryIndexProps.Builder gsi =
          GlobalSecondaryIndexProps.builder()
              .indexName(index.name())
              .partitionKey(stringKey(index.partitionKey()))
              .projectionType(projection(index.projection()));
      index.sortKey().ifPresent(key -> gsi.sortKey(stringKey(key)));
      if (!index.nonKeyAttributes().isEmpty()) {
        gsi.nonKeyAttributes(index.nonKeyAttributes());
      }
      table.addGlobalSecondaryIndex(gsi.build());
    }
    for (TableSpec.Index index : spec.localIndexes()) {
      LocalSecondaryIndexProps.Builder lsi =
          LocalSecondaryIndexProps.builder()
              .indexName(index.name())
              .sortKey(stringKey(index.sortKey().orElseThrow()))
              .projectionType(projection(index.projection()));
      if (!index.nonKeyAttributes().isEmpty()) {
        lsi.nonKeyAttributes(index.nonKeyAttributes());
      }
      table.addLocalSecondaryIndex(lsi.build());
    }
    return table;
  }

  private static Attribute stringKey(String name) {
    return Attribute.builder().name(name).type(AttributeType.STRING).build();
  }

  private static ProjectionType projection(TableSpec.Projection projection) {
    return switch (projection) {
      case ALL -> ProjectionType.ALL;
      case KEYS_ONLY -> ProjectionType.KEYS_ONLY;
      case INCLUDE -> ProjectionType.INCLUDE;
    };
  }

  /** "ai-cache" becomes "AiCache"; "users" becomes "Users". */
  private static String constructId(String suffix) {
    StringBuilder id = new StringBuilder();
    for (String part : suffix.split("-")) {
      id.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
    }
    return id.toString();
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

  /** The user data table built from {@code spec}, for grants. */
  public Table table(TableSpec spec) {
    Table table = userDataTables.get(spec.suffix());
    if (table == null) {
      throw new IllegalArgumentException("No table for " + spec.suffix());
    }
    return table;
  }
}
