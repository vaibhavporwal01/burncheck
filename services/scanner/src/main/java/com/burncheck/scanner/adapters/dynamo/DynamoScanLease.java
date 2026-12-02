package com.burncheck.scanner.adapters.dynamo;

import com.burncheck.common.checks.CheckRegistry;
import com.burncheck.common.checks.CoverageNote;
import com.burncheck.scanner.application.port.Lease;
import com.burncheck.scanner.application.port.ScanLease;
import com.burncheck.scanner.domain.CoverageGap;
import com.burncheck.scanner.domain.ScanOutcome;
import com.burncheck.scanner.domain.ScanRequest;
import com.burncheck.scanner.domain.ScanStatus;
import com.burncheck.store.items.ScanItem;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Expression;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;
import software.amazon.awssdk.enhanced.dynamodb.model.IgnoreNullsMode;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;

/**
 * The scan lease on {@code scans}, using conditional UpdateItem only (the scanner's only access to
 * that table). Every write names only the attributes it sets.
 */
public final class DynamoScanLease implements ScanLease {

  /** Scans and their summaries are kept 30 days (docs/adr/0004). */
  static final Duration RETENTION = Duration.ofDays(30);

  private final DynamoDbTable<ScanItem> scans;

  public DynamoScanLease(DynamoDbEnhancedClient client, String tableName) {
    this.scans = client.table(tableName, TableSchema.fromBean(ScanItem.class));
  }

  @Override
  public Optional<Lease> acquire(
      ScanRequest request, String attemptId, Instant now, Instant leaseUntil) {
    ScanItem update = key(request.uid(), request.scanId());
    update.setStatus(ScanStatus.RUNNING.name());
    update.setAttemptId(attemptId);
    update.setLeaseUntil(leaseUntil.getEpochSecond());
    update.setStartedAt(now.toString());
    Expression free =
        Expression.builder()
            .expression(
                "#bcLink = :bcLink AND (#bcStatus = :bcQueued"
                    + " OR (#bcStatus = :bcRunning AND #bcLease < :bcNow))")
            .putExpressionName("#bcLink", "linkId")
            .putExpressionName("#bcStatus", "status")
            .putExpressionName("#bcLease", "leaseUntil")
            .putExpressionValue(":bcLink", s(request.linkId()))
            .putExpressionValue(":bcQueued", s(ScanStatus.QUEUED.name()))
            .putExpressionValue(":bcRunning", s(ScanStatus.RUNNING.name()))
            .putExpressionValue(":bcNow", n(now.getEpochSecond()))
            .build();
    if (!update(update, free)) {
      return Optional.empty();
    }
    return Optional.of(new Lease(request.uid(), request.scanId(), attemptId));
  }

  @Override
  public boolean release(Lease lease) {
    ScanItem update = key(lease.uid(), lease.scanId());
    update.setStatus(ScanStatus.QUEUED.name());
    update.setLeaseUntil(0L);
    return update(update, ownedBy(lease));
  }

  @Override
  public boolean finish(Lease lease, ScanOutcome outcome) {
    ScanItem update = key(lease.uid(), lease.scanId());
    update.setStatus(outcome.status().name());
    update.setFinishedAt(outcome.finishedAt().toString());
    outcome.failureReason().ifPresent(update::setFailureReason);
    update.setCheckRegistryVersion(CheckRegistry.VERSION);
    update.setFindingCount(outcome.findings().size());
    Map<String, Integer> counts = new LinkedHashMap<>();
    outcome.severityCounts().forEach((severity, count) -> counts.put(severity.name(), count));
    update.setSeverityCounts(counts);
    update.setCoverageGaps(outcome.gaps().stream().map(CoverageGap::encode).toList());
    update.setCoverageNotes(outcome.notes().stream().map(CoverageNote::id).toList());
    outcome
        .burn()
        .ifPresent(burn -> {
          update.setBurnLowCents(burn.monthly().low());
          update.setBurnHighCents(burn.monthly().high());
          update.setBurnBasis(burn.runway().burnBasis().name());
          burn.runway().projectedRunOutOn().ifPresent(d -> update.setRunwayOn(d.toString()));
          burn.runway().daysLeft().ifPresent(update::setRunwayDaysLeft);
        });
    update.setExpiresAt(outcome.finishedAt().plus(RETENTION).getEpochSecond());
    return update(update, ownedBy(lease));
  }

  private boolean update(ScanItem item, Expression condition) {
    try {
      scans.updateItem(r ->
          r.item(item).ignoreNullsMode(IgnoreNullsMode.MAPS_ONLY).conditionExpression(condition));
      return true;
    } catch (ConditionalCheckFailedException e) {
      return false;
    }
  }

  private static Expression ownedBy(Lease lease) {
    return Expression.builder()
        .expression("#bcStatus = :bcRunning AND #bcAttempt = :bcAttempt")
        .putExpressionName("#bcStatus", "status")
        .putExpressionName("#bcAttempt", "attemptId")
        .putExpressionValue(":bcRunning", s(ScanStatus.RUNNING.name()))
        .putExpressionValue(":bcAttempt", s(lease.attemptId()))
        .build();
  }

  private static ScanItem key(String uid, String scanId) {
    ScanItem item = new ScanItem();
    item.setUid(uid);
    item.setScanId(scanId);
    return item;
  }

  private static AttributeValue s(String value) {
    return AttributeValue.fromS(value);
  }

  private static AttributeValue n(long value) {
    return AttributeValue.fromN(Long.toString(value));
  }
}
