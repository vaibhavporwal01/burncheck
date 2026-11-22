package com.burncheck.infra;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.burncheck.store.Keys;
import com.burncheck.store.TableSpec;
import com.burncheck.store.Tables;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import software.amazon.awscdk.assertions.Template;

class DataStackTest {

  private static final Set<String> SHORT_LIVED =
      Set.of("burncheck-dev-idempotency", "burncheck-dev-quotas", "burncheck-dev-ai-cache");

  private final Template template = TestApp.template(TestApp.stacks().data());

  static Stream<TableSpec> userDataTables() {
    return Tables.ALL.stream();
  }

  @Test
  void theShortLivedAndUserDataTablesExistAndNoOthers() {
    Set<String> expected = new HashSet<>(SHORT_LIVED);
    Tables.ALL.forEach(spec -> expected.add(name(spec)));
    assertEquals(
        expected,
        tables().values().stream()
            .map(t -> (String) properties(t).get("TableName"))
            .collect(Collectors.toSet()));
  }

  @Test
  void everyTableIsOnDemand() {
    tables()
        .forEach((id, t) -> assertEquals("PAY_PER_REQUEST", properties(t).get("BillingMode"), id));
  }

  @Test
  void shortLivedTablesHaveTtlAndAreDestroyedWithTheStack() {
    tables()
        .forEach((id, t) -> {
          if (SHORT_LIVED.contains(properties(t).get("TableName"))) {
            assertEquals(true, ttl(t).get("Enabled"), id);
            assertEquals("Delete", t.get("DeletionPolicy"), id);
          }
        });
  }

  @ParameterizedTest
  @MethodSource("userDataTables")
  void userDataTableIsBackedUpEncryptedAndProtected(TableSpec spec) {
    Map<String, Object> table = byName(spec);
    Map<String, Object> properties = properties(table);
    assertEquals(
        Map.of("PointInTimeRecoveryEnabled", true),
        properties.get("PointInTimeRecoverySpecification"),
        spec.suffix());
    // SSEEnabled without a key ARN is the AWS-managed key (aws/dynamodb), KMS by default.
    assertEquals(Map.of("SSEEnabled", true), properties.get("SSESpecification"), spec.suffix());
    assertEquals(true, properties.get("DeletionProtectionEnabled"), spec.suffix());
    assertEquals("Retain", table.get("DeletionPolicy"), spec.suffix());
    assertEquals("Retain", table.get("UpdateReplacePolicy"), spec.suffix());
  }

  @ParameterizedTest
  @MethodSource("userDataTables")
  void userDataTableTtlMatchesTheSpec(TableSpec spec) {
    Map<String, Object> table = byName(spec);
    if (spec.ttlAttribute().isPresent()) {
      assertEquals(Map.of("AttributeName", spec.ttlAttribute().get(), "Enabled", true), ttl(table));
    } else {
      assertFalse(properties(table).containsKey("TimeToLiveSpecification"), spec.suffix());
    }
  }

  @ParameterizedTest
  @MethodSource("userDataTables")
  void userDataTableKeysAndIndexesMatchTheSpec(TableSpec spec) {
    Map<String, Object> properties = properties(byName(spec));
    assertEquals(keySchema(spec.partitionKey(), spec.sortKey()), properties.get("KeySchema"));
    assertEquals(
        indexes(spec.globalIndexes()),
        indexes(properties, "GlobalSecondaryIndexes"),
        spec.suffix() + " GSIs");
    assertEquals(
        indexes(spec.localIndexes()),
        indexes(properties, "LocalSecondaryIndexes"),
        spec.suffix() + " LSIs");
  }

  /** Ownership checks and account deletion both rely on uid being the partition key. */
  @Test
  void everyUserOwnedTableIsPartitionedByUid() {
    Tables.ownedByUser()
        .forEach(spec -> {
          @SuppressWarnings("unchecked")
          List<Map<String, Object>> keys =
              (List<Map<String, Object>>) properties(byName(spec)).get("KeySchema");
          assertEquals(
              Map.of("AttributeName", Keys.UID, "KeyType", "HASH"), keys.get(0), spec.suffix());
        });
  }

  @Test
  void noTableInThisStackIsMissingFromTheSpecOrTheShortLivedList() {
    tables()
        .values()
        .forEach(t -> {
          String name = (String) properties(t).get("TableName");
          assertTrue(
              SHORT_LIVED.contains(name) || Tables.ALL.stream().anyMatch(s -> name(s).equals(name)),
              name);
        });
  }

  private static String name(TableSpec spec) {
    return "burncheck-dev-" + spec.suffix();
  }

  private static List<Map<String, Object>> keySchema(
      String partitionKey, Optional<String> sortKey) {
    List<Map<String, Object>> keys = new ArrayList<>();
    keys.add(Map.of("AttributeName", partitionKey, "KeyType", "HASH"));
    sortKey.ifPresent(k -> keys.add(Map.of("AttributeName", k, "KeyType", "RANGE")));
    return keys;
  }

  /** index name to [key schema, projection type, non-key attributes], from the spec. */
  private static Map<String, List<Object>> indexes(List<TableSpec.Index> indexes) {
    return indexes.stream()
        .collect(
            Collectors.toMap(
                TableSpec.Index::name,
                i ->
                    List.<Object>of(
                        keySchema(i.partitionKey(), i.sortKey()),
                        i.projection().name(),
                        i.nonKeyAttributes())));
  }

  /** The same summary, from the template. */
  @SuppressWarnings("unchecked")
  private static Map<String, List<Object>> indexes(
      Map<String, Object> properties, String property) {
    List<Map<String, Object>> indexes =
        (List<Map<String, Object>>) properties.getOrDefault(property, List.of());
    return indexes.stream()
        .collect(
            Collectors.toMap(
                i -> (String) i.get("IndexName"),
                i -> {
                  Map<String, Object> projection = (Map<String, Object>) i.get("Projection");
                  return List.<Object>of(
                      i.get("KeySchema"),
                      projection.get("ProjectionType"),
                      projection.getOrDefault("NonKeyAttributes", List.of()));
                }));
  }

  private Map<String, Object> byName(TableSpec spec) {
    return tables().values().stream()
        .filter(t -> name(spec).equals(properties(t).get("TableName")))
        .findFirst()
        .orElseThrow(() -> new AssertionError("no table " + name(spec)));
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> properties(Map<String, Object> resource) {
    return (Map<String, Object>) resource.get("Properties");
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> ttl(Map<String, Object> resource) {
    return (Map<String, Object>) properties(resource).get("TimeToLiveSpecification");
  }

  private Map<String, Map<String, Object>> tables() {
    return template.findResources("AWS::DynamoDB::Table");
  }
}
