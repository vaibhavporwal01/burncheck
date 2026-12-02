package com.burncheck.scanner.adapters.dynamo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.burncheck.common.checks.CheckRegistry;
import com.burncheck.common.domain.Severity;
import com.burncheck.common.money.CentsRange;
import com.burncheck.common.money.Runway;
import com.burncheck.common.security.UntrustedText;
import com.burncheck.scanner.application.port.Lease;
import com.burncheck.scanner.domain.CoverageGap;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.ScanOutcome;
import com.burncheck.scanner.domain.ScanRequest;
import com.burncheck.scanner.domain.ScanStatus;
import com.burncheck.store.Tables;
import com.burncheck.store.items.ScanItem;
import com.burncheck.store.testing.DynamoDbLocal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;

/** The lease rules on the real conditional expressions, in DynamoDB Local (Docker required). */
class DynamoScanLeaseTest {

  private static final Instant T0 = Instant.parse("2026-11-23T10:00:00Z");
  private static final Duration LEASE = Duration.ofMinutes(11);

  private static DynamoDbEnhancedClient enhanced;
  private static String scansTable;

  private DynamoDbTable<ScanItem> scans;
  private DynamoScanLease lease;
  private ScanRequest request;

  @BeforeAll
  static void tables() {
    var client = DynamoDbLocal.start();
    String prefix = DynamoDbLocal.createAllTables(client);
    enhanced = DynamoDbEnhancedClient.builder().dynamoDbClient(client).build();
    scansTable = Tables.SCANS.tableName(prefix);
  }

  @BeforeEach
  void queuedScan() {
    scans = enhanced.table(scansTable, TableSchema.fromBean(ScanItem.class));
    lease = new DynamoScanLease(enhanced, scansTable);
    request = new ScanRequest("uid1", UUID.randomUUID().toString(), UUID.randomUUID().toString());
    ScanItem item = new ScanItem();
    item.setUid(request.uid());
    item.setScanId(request.scanId());
    item.setLinkId(request.linkId());
    item.setLinkSort(request.linkId() + "#" + request.scanId());
    item.setStatus(ScanStatus.QUEUED.name());
    scans.putItem(item);
  }

  @Test
  void aQueuedScanIsAcquiredOnceWhileTheLeaseIsLive() {
    Optional<Lease> first = lease.acquire(request, "A", T0, T0.plus(LEASE));
    assertTrue(first.isPresent());
    ScanItem row = row();
    assertEquals("RUNNING", row.getStatus());
    assertEquals("A", row.getAttemptId());
    assertEquals(T0.plus(LEASE).getEpochSecond(), row.getLeaseUntil());
    assertEquals(request.linkId(), row.getLinkId(), "other attributes are left alone");

    assertTrue(lease.acquire(request, "B", T0.plusSeconds(60), T0.plus(LEASE)).isEmpty());
  }

  @Test
  void retryAfterThrottleReleaseLetsTheNextDeliveryAcquireAtOnce() {
    Lease a = lease.acquire(request, "A", T0, T0.plus(LEASE)).orElseThrow();
    assertTrue(lease.release(a));
    assertEquals("QUEUED", row().getStatus());

    Lease b = lease.acquire(request, "B", T0.plusSeconds(1), T0.plus(LEASE)).orElseThrow();
    assertTrue(
        lease.finish(b, ScanOutcome.finished(List.of(), List.of(), List.of(), T0.plusSeconds(30))));
    assertEquals("COMPLETED", row().getStatus());
  }

  @Test
  void crashThenRedeliverTakesOverOnlyAfterExpiryAndFencesTheOldAttempt() {
    Lease crashed = lease.acquire(request, "A", T0, T0.plus(LEASE)).orElseThrow();

    // Live lease: refused.
    assertTrue(
        lease.acquire(request, "B", T0.plus(Duration.ofMinutes(10)), T0.plus(LEASE)).isEmpty());

    // Expired lease: taken over.
    Instant later = T0.plus(LEASE).plusSeconds(1);
    Lease b = lease.acquire(request, "B", later, later.plus(LEASE)).orElseThrow();
    assertEquals("B", row().getAttemptId());

    // The crashed attempt's late writes are rejected.
    assertFalse(lease.release(crashed));
    assertFalse(lease.finish(crashed, ScanOutcome.failed(ScanStatus.FAILED, "X", later)));
    assertEquals("RUNNING", row().getStatus());
    assertEquals("B", row().getAttemptId());

    assertTrue(lease.finish(b, ScanOutcome.finished(List.of(), List.of(), List.of(), later)));
  }

  @Test
  void aFinishedScanIsNeverAcquiredAgain() {
    Lease a = lease.acquire(request, "A", T0, T0.plus(LEASE)).orElseThrow();
    assertTrue(lease.finish(a, ScanOutcome.finished(List.of(), List.of(), List.of(), T0)));

    Instant muchLater = T0.plus(Duration.ofDays(1));
    assertTrue(lease.acquire(request, "B", muchLater, muchLater.plus(LEASE)).isEmpty());
  }

  @Test
  void aMessageNamingAnotherLinkOrAnUnknownScanIsRefused() {
    ScanRequest otherLink =
        new ScanRequest(request.uid(), UUID.randomUUID().toString(), request.scanId());
    assertTrue(lease.acquire(otherLink, "A", T0, T0.plus(LEASE)).isEmpty());

    ScanRequest unknown =
        new ScanRequest(request.uid(), request.linkId(), UUID.randomUUID().toString());
    assertTrue(lease.acquire(unknown, "A", T0, T0.plus(LEASE)).isEmpty());
    assertEquals(
        null,
        scans.getItem(
            Key.builder().partitionValue(unknown.uid()).sortValue(unknown.scanId()).build()),
        "a refused acquire never creates an item");

    ScanRequest otherUser = new ScanRequest("uid2", request.linkId(), request.scanId());
    assertTrue(lease.acquire(otherUser, "A", T0, T0.plus(LEASE)).isEmpty());
  }

  @Test
  void finishStoresTheSummary() {
    Lease a = lease.acquire(request, "A", T0, T0.plus(LEASE)).orElseThrow();
    Finding finding =
        new Finding(
            "ec2-running",
            Severity.MEDIUM,
            "arn:aws:ec2:ap-south-1:111122223333:instance/i-1",
            "ap-south-1",
            UntrustedText.of("box"),
            Map.of(),
            Optional.empty());
    CoverageGap gap = new CoverageGap("eu-west-1", "ec2", CoverageGap.Reason.THROTTLED);
    Instant end = T0.plusSeconds(90);

    assertTrue(
        lease.finish(
            a,
            ScanOutcome.finished(
                List.of(finding), List.of(gap), List.of(CheckRegistry.S3_ACL_NOT_CHECKED), end)));

    ScanItem row = row();
    assertEquals("PARTIAL", row.getStatus());
    assertEquals(1, row.getFindingCount());
    assertEquals(Map.of("MEDIUM", 1), row.getSeverityCounts());
    assertEquals(List.of("eu-west-1|ec2|THROTTLED"), row.getCoverageGaps());
    assertEquals(List.of("s3-acl-not-checked"), row.getCoverageNotes());
    assertEquals(CheckRegistry.VERSION, row.getCheckRegistryVersion());
    assertEquals(end.toString(), row.getFinishedAt());
    assertEquals(end.plus(Duration.ofDays(30)).getEpochSecond(), row.getExpiresAt());
  }

  @Test
  void burnAndRunwayAreStoredWithTheSummary() {
    Lease a = lease.acquire(request, "A", T0, T0.plus(LEASE)).orElseThrow();
    CentsRange burn = new CentsRange(8118, 44_618);
    Runway runway =
        Runway.project(LocalDate.of(2026, 11, 29), Optional.of(10_000L), Optional.empty(), burn);

    assertTrue(
        lease.finish(
            a,
            ScanOutcome.finished(
                List.of(),
                List.of(),
                List.of(),
                Optional.of(new ScanOutcome.Burn(burn, runway)),
                T0.plusSeconds(60))));

    ScanItem row = row();
    assertEquals(8118L, row.getBurnLowCents());
    assertEquals(44_618L, row.getBurnHighCents());
    assertEquals("RANGE_HIGH", row.getBurnBasis());
    assertEquals("2026-12-05", row.getRunwayOn());
    assertEquals(6L, row.getRunwayDaysLeft());
  }

  @Test
  void aFailedScanStoresNoBurn() {
    Lease a = lease.acquire(request, "A", T0, T0.plus(LEASE)).orElseThrow();
    assertTrue(lease.finish(a, ScanOutcome.failed(ScanStatus.FAILED, "ACCESS_DENIED", T0)));
    assertEquals(null, row().getBurnLowCents());
    assertEquals(null, row().getRunwayOn());
  }

  @Test
  void failureReasonIsStored() {
    Lease a = lease.acquire(request, "A", T0, T0.plus(LEASE)).orElseThrow();
    assertTrue(lease.finish(a, ScanOutcome.failed(ScanStatus.FAILED, "ACCESS_DENIED", T0)));
    assertEquals("FAILED", row().getStatus());
    assertEquals("ACCESS_DENIED", row().getFailureReason());
  }

  private ScanItem row() {
    return scans.getItem(
        Key.builder().partitionValue(request.uid()).sortValue(request.scanId()).build());
  }
}
