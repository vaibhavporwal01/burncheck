package com.burncheck.store.testing;

import com.burncheck.store.TableSpec;
import com.burncheck.store.Tables;
import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeDefinition;
import software.amazon.awssdk.services.dynamodb.model.BillingMode;
import software.amazon.awssdk.services.dynamodb.model.CreateTableRequest;
import software.amazon.awssdk.services.dynamodb.model.GlobalSecondaryIndex;
import software.amazon.awssdk.services.dynamodb.model.KeySchemaElement;
import software.amazon.awssdk.services.dynamodb.model.KeyType;
import software.amazon.awssdk.services.dynamodb.model.LocalSecondaryIndex;
import software.amazon.awssdk.services.dynamodb.model.Projection;
import software.amazon.awssdk.services.dynamodb.model.ProjectionType;
import software.amazon.awssdk.services.dynamodb.model.ScalarAttributeType;

/**
 * DynamoDB Local in a container, shared by every test in the JVM, with the user data tables created
 * from {@link Tables#ALL} exactly as infra builds them.
 *
 * <p>Needs Docker. Without it, {@link #start()} throws and the tests fail: they are never skipped,
 * locally or in CI.
 */
public final class DynamoDbLocal {

  /** Pinned: same image locally and in CI. */
  public static final String IMAGE = "amazon/dynamodb-local:3.3.2";

  private static final int PORT = 8000;
  private static GenericContainer<?> container;
  private static int prefixCounter;

  private DynamoDbLocal() {}

  /** Starts the container once per JVM and returns a client for it. */
  public static synchronized DynamoDbClient start() {
    if (container == null) {
      GenericContainer<?> started =
          new GenericContainer<>(DockerImageName.parse(IMAGE))
              .withCommand("-jar", "DynamoDBLocal.jar", "-inMemory", "-sharedDb")
              .withExposedPorts(PORT);
      started.start();
      container = started;
    }
    return DynamoDbClient.builder()
        .endpointOverride(
            URI.create("http://" + container.getHost() + ":" + container.getMappedPort(PORT)))
        .region(Region.AP_SOUTH_1)
        .credentialsProvider(
            StaticCredentialsProvider.create(AwsBasicCredentials.create("local", "local")))
        .httpClient(UrlConnectionHttpClient.create())
        .build();
  }

  /**
   * Creates every table in {@link Tables#ALL} under a fresh stage prefix, so tests never share
   * rows. Returns the prefix, e.g. "test3".
   */
  public static synchronized String createAllTables(DynamoDbClient client) {
    String prefix = "test" + (++prefixCounter);
    for (TableSpec spec : Tables.ALL) {
      client.createTable(request(spec, prefix));
    }
    return prefix;
  }

  static CreateTableRequest request(TableSpec spec, String prefix) {
    Set<String> keyAttributes = new LinkedHashSet<>();
    keyAttributes.add(spec.partitionKey());
    spec.sortKey().ifPresent(keyAttributes::add);

    List<GlobalSecondaryIndex> gsis = new ArrayList<>();
    for (TableSpec.Index index : spec.globalIndexes()) {
      keyAttributes.add(index.partitionKey());
      index.sortKey().ifPresent(keyAttributes::add);
      gsis.add(
          GlobalSecondaryIndex.builder()
              .indexName(index.name())
              .keySchema(keys(index.partitionKey(), index.sortKey()))
              .projection(projection(index))
              .build());
    }
    List<LocalSecondaryIndex> lsis = new ArrayList<>();
    for (TableSpec.Index index : spec.localIndexes()) {
      index.sortKey().ifPresent(keyAttributes::add);
      lsis.add(
          LocalSecondaryIndex.builder()
              .indexName(index.name())
              .keySchema(keys(index.partitionKey(), index.sortKey()))
              .projection(projection(index))
              .build());
    }

    CreateTableRequest.Builder request =
        CreateTableRequest.builder()
            .tableName(spec.tableName(prefix))
            .billingMode(BillingMode.PAY_PER_REQUEST)
            .keySchema(keys(spec.partitionKey(), spec.sortKey()))
            .attributeDefinitions(
                keyAttributes.stream()
                    .map(name ->
                        AttributeDefinition.builder()
                            .attributeName(name)
                            .attributeType(ScalarAttributeType.S)
                            .build())
                    .toList());
    if (!gsis.isEmpty()) {
      request.globalSecondaryIndexes(gsis);
    }
    if (!lsis.isEmpty()) {
      request.localSecondaryIndexes(lsis);
    }
    return request.build();
  }

  private static List<KeySchemaElement> keys(String partitionKey, Optional<String> sortKey) {
    List<KeySchemaElement> keys = new ArrayList<>();
    keys.add(KeySchemaElement.builder().attributeName(partitionKey).keyType(KeyType.HASH).build());
    sortKey.ifPresent(sk ->
        keys.add(KeySchemaElement.builder().attributeName(sk).keyType(KeyType.RANGE).build()));
    return keys;
  }

  private static Projection projection(TableSpec.Index index) {
    Projection.Builder projection =
        Projection.builder()
            .projectionType(
                switch (index.projection()) {
                  case ALL -> ProjectionType.ALL;
                  case KEYS_ONLY -> ProjectionType.KEYS_ONLY;
                  case INCLUDE -> ProjectionType.INCLUDE;
                });
    if (!index.nonKeyAttributes().isEmpty()) {
      projection.nonKeyAttributes(index.nonKeyAttributes());
    }
    return projection.build();
  }
}
