package com.burncheck.store;

import static com.burncheck.store.TableSpec.Projection.INCLUDE;
import static com.burncheck.store.TableSpec.Projection.KEYS_ONLY;

import com.burncheck.store.TableSpec.Index;
import com.burncheck.store.TableSpec.Projection;
import java.util.List;
import java.util.Optional;

/**
 * The user data tables (docs/adr/0004-dynamodb-instead-of-dsql.md has the access patterns behind
 * each key). The short-lived idempotency, quotas and ai-cache tables are defined in infra
 * DataStack.
 */
public final class Tables {

  /** Profile, preferences, FCM tokens. Sparse GSI finds deletions that stopped partway. */
  public static final TableSpec USERS =
      new TableSpec(
          "users",
          Keys.UID,
          Optional.empty(),
          Optional.empty(),
          true,
          List.of(
              gsi(
                  "pendingDeletion",
                  Keys.DELETION_STATE,
                  Optional.of(Keys.DELETION_REQUESTED_AT),
                  KEYS_ONLY)),
          List.of());

  /** Account links. GSIs: CloudFormation callback by link id, and the daily scan schedule. */
  public static final TableSpec LINKS =
      new TableSpec(
          "links",
          Keys.UID,
          Optional.of(Keys.LINK_ID),
          Optional.empty(),
          true,
          List.of(
              gsi("byLinkId", Keys.LINK_ID, Optional.empty(), KEYS_ONLY),
              gsi("byScanSlot", Keys.SCAN_SLOT, Optional.of(Keys.LINK_ID), KEYS_ONLY)),
          List.of());

  /** Scans with their report summary. Kept 30 days; daily summaries live in history. */
  public static final TableSpec SCANS =
      new TableSpec(
          "scans",
          Keys.UID,
          Optional.of(Keys.SCAN_ID),
          Optional.of(Keys.EXPIRES_AT),
          true,
          List.of(),
          List.of(lsi("byLink", Keys.LINK_SORT, Projection.ALL)));

  /** Findings with fix and snooze status. Ids are stable across scans. */
  public static final TableSpec FINDINGS =
      new TableSpec(
          "findings",
          Keys.UID,
          Optional.of(Keys.FINDING_ID),
          Optional.of(Keys.EXPIRES_AT),
          true,
          List.of(),
          List.of(
              lsi("byLink", Keys.LINK_SORT, Projection.ALL),
              lsi("fixedByLink", Keys.LINK_FIXED_AT, Projection.ALL)));

  /** One summary per link per UTC day (score, burn, credits, runway, saved). Kept 12 months. */
  public static final TableSpec HISTORY =
      new TableSpec(
          "history",
          Keys.UID,
          Optional.of(Keys.LINK_DAY),
          Optional.of(Keys.EXPIRES_AT),
          true,
          List.of(),
          List.of());

  /** Low-volume user documents: plans, AI conversations, teardowns, incidents, wrong reports. */
  public static final TableSpec RECORDS =
      new TableSpec(
          "records",
          Keys.UID,
          Optional.of(Keys.RECORD_KEY),
          Optional.of(Keys.EXPIRES_AT),
          true,
          List.of(
              new Index(
                  "adminQueue",
                  Keys.QUEUE,
                  Optional.of(Keys.CREATED_AT),
                  INCLUDE,
                  List.of(Keys.RECORD_KEY))),
          List.of());

  /** Global reference data: the compact price table and the cached USD to INR rate. */
  public static final TableSpec REFERENCE =
      new TableSpec(
          "reference",
          Keys.PK,
          Optional.of(Keys.SK),
          Optional.of(Keys.EXPIRES_AT),
          false,
          List.of(),
          List.of());

  /** Open WebSocket connections, for scan progress. API Gateway closes them within 2 hours. */
  public static final TableSpec CONNECTIONS =
      new TableSpec(
          "connections",
          Keys.UID,
          Optional.of(Keys.CONNECTION_ID),
          Optional.of(Keys.EXPIRES_AT),
          true,
          List.of(),
          List.of());

  public static final List<TableSpec> ALL =
      List.of(USERS, LINKS, SCANS, FINDINGS, HISTORY, RECORDS, REFERENCE, CONNECTIONS);

  private Tables() {}

  /** The tables account deletion must empty for a uid. Derived, so a new table can't be missed. */
  public static List<TableSpec> ownedByUser() {
    return ALL.stream().filter(TableSpec::ownedByUser).toList();
  }

  private static Index gsi(
      String name, String partitionKey, Optional<String> sortKey, Projection projection) {
    return new Index(name, partitionKey, sortKey, projection, List.of());
  }

  private static Index lsi(String name, String sortKey, Projection projection) {
    return new Index(name, Keys.UID, Optional.of(sortKey), projection, List.of());
  }
}
