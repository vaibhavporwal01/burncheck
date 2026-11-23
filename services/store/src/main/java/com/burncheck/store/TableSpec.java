package com.burncheck.store;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * One DynamoDB table: what infra creates and what the repositories read and write. All key
 * attributes are strings.
 *
 * @param suffix table name after the stage prefix, e.g. "links" becomes "burncheck-dev-links"
 * @param partitionKey partition key attribute
 * @param sortKey sort key attribute, if any
 * @param ttlAttribute epoch-seconds attribute DynamoDB expires items on, if any
 * @param ownedByUser true when every item belongs to one user. Such tables use {@link Keys#UID} as
 *     partition key, so ownership checks are key lookups and account deletion is one query per
 *     table.
 * @param globalIndexes global secondary indexes
 * @param localIndexes local secondary indexes (same partition key as the table)
 */
public record TableSpec(
    String suffix,
    String partitionKey,
    Optional<String> sortKey,
    Optional<String> ttlAttribute,
    boolean ownedByUser,
    List<Index> globalIndexes,
    List<Index> localIndexes) {

  public TableSpec {
    Objects.requireNonNull(suffix);
    Objects.requireNonNull(partitionKey);
    Objects.requireNonNull(sortKey);
    Objects.requireNonNull(ttlAttribute);
    globalIndexes = List.copyOf(globalIndexes);
    localIndexes = List.copyOf(localIndexes);
    if (ownedByUser && !partitionKey.equals(Keys.UID)) {
      throw new IllegalArgumentException(suffix + ": user-owned tables are keyed by uid");
    }
    if (!localIndexes.isEmpty() && sortKey.isEmpty()) {
      throw new IllegalArgumentException(suffix + ": a local index needs a table sort key");
    }
  }

  /** The deployed table name for a stage prefix: "burncheck-dev" gives "burncheck-dev-links". */
  public String tableName(String stagePrefix) {
    Objects.requireNonNull(stagePrefix);
    return stagePrefix + "-" + suffix;
  }

  /** What an index copies from the table. */
  public enum Projection {
    ALL,
    KEYS_ONLY,
    INCLUDE
  }

  /**
   * A secondary index. For a local index, {@code partitionKey} must equal the table's.
   *
   * @param nonKeyAttributes attributes copied when {@code projection} is INCLUDE
   */
  public record Index(
      String name,
      String partitionKey,
      Optional<String> sortKey,
      Projection projection,
      List<String> nonKeyAttributes) {

    public Index {
      Objects.requireNonNull(name);
      Objects.requireNonNull(partitionKey);
      Objects.requireNonNull(sortKey);
      Objects.requireNonNull(projection);
      nonKeyAttributes = List.copyOf(nonKeyAttributes);
      if ((projection == Projection.INCLUDE) == nonKeyAttributes.isEmpty()) {
        throw new IllegalArgumentException(name + ": INCLUDE needs attributes, others take none");
      }
    }
  }
}
