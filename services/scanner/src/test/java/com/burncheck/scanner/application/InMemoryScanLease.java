package com.burncheck.scanner.application;

import com.burncheck.scanner.application.port.Lease;
import com.burncheck.scanner.application.port.ScanLease;
import com.burncheck.scanner.domain.ScanOutcome;
import com.burncheck.scanner.domain.ScanRequest;
import com.burncheck.scanner.domain.ScanStatus;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * The lease rules in memory, for use-case tests. DynamoScanLeaseTest checks the same rules on the
 * real conditional expressions in DynamoDB Local.
 */
final class InMemoryScanLease implements ScanLease {

  static final class Row {
    String linkId;
    ScanStatus status = ScanStatus.QUEUED;
    String attemptId;
    Instant leaseUntil = Instant.EPOCH;
    ScanOutcome outcome;
  }

  final Map<String, Row> rows = new HashMap<>();

  Row queue(ScanRequest request) {
    Row row = new Row();
    row.linkId = request.linkId();
    rows.put(request.uid() + "/" + request.scanId(), row);
    return row;
  }

  Row row(ScanRequest request) {
    return rows.get(request.uid() + "/" + request.scanId());
  }

  @Override
  public Optional<Lease> acquire(
      ScanRequest request, String attemptId, Instant now, Instant leaseUntil) {
    Row row = row(request);
    if (row == null || !row.linkId.equals(request.linkId())) {
      return Optional.empty();
    }
    boolean free =
        row.status == ScanStatus.QUEUED
            || (row.status == ScanStatus.RUNNING && row.leaseUntil.isBefore(now));
    if (!free) {
      return Optional.empty();
    }
    row.status = ScanStatus.RUNNING;
    row.attemptId = attemptId;
    row.leaseUntil = leaseUntil;
    return Optional.of(new Lease(request.uid(), request.scanId(), attemptId));
  }

  @Override
  public boolean release(Lease lease) {
    Row row = rows.get(lease.uid() + "/" + lease.scanId());
    if (row == null
        || row.status != ScanStatus.RUNNING
        || !lease.attemptId().equals(row.attemptId)) {
      return false;
    }
    row.status = ScanStatus.QUEUED;
    row.leaseUntil = Instant.EPOCH;
    return true;
  }

  @Override
  public boolean finish(Lease lease, ScanOutcome outcome) {
    Row row = rows.get(lease.uid() + "/" + lease.scanId());
    if (row == null
        || row.status != ScanStatus.RUNNING
        || !lease.attemptId().equals(row.attemptId)) {
      return false;
    }
    row.status = outcome.status();
    row.outcome = outcome;
    return true;
  }
}
