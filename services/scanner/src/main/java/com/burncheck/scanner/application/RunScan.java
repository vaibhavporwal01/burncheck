package com.burncheck.scanner.application;

import com.burncheck.scanner.application.port.AccountReader;
import com.burncheck.scanner.application.port.AssumeRoleDeniedException;
import com.burncheck.scanner.application.port.KillSwitch;
import com.burncheck.scanner.application.port.Lease;
import com.burncheck.scanner.application.port.LinkReader;
import com.burncheck.scanner.application.port.RetryableScanException;
import com.burncheck.scanner.application.port.RoleAssumer;
import com.burncheck.scanner.application.port.ScanLease;
import com.burncheck.scanner.domain.CoverageNotes;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.InvalidLinkException;
import com.burncheck.scanner.domain.ScanOutcome;
import com.burncheck.scanner.domain.ScanRequest;
import com.burncheck.scanner.domain.ScanStatus;
import com.burncheck.scanner.domain.ScanTarget;
import com.burncheck.scanner.domain.checks.Check;
import com.burncheck.scanner.domain.inventory.Inventory;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Runs one scan for one queue delivery.
 *
 * <ol>
 *   <li>Take the lease. If another attempt holds a live one, or the scan is finished, stop.
 *   <li>Load the link from storage (never from the message).
 *   <li>Read the soft kill switch, immediately before AssumeRole.
 *   <li>Assume the student's role once, read every region, run every check.
 *   <li>Write the outcome, only while still holding the lease.
 * </ol>
 *
 * <p>On a temporary failure the lease is released before returning {@link Disposition#RETRY}, so
 * the redelivery can take the scan at once. If the worker dies instead, the lease expires and the
 * redelivery takes over then.
 */
public final class RunScan {

  /** What the queue should do with the message. */
  public enum Disposition {
    /** Done, or nothing to do: delete the message. */
    ACK,
    /** Temporary failure: leave the message for SQS to redeliver. */
    RETRY
  }

  /** Reasons stored on BLOCKED and FAILED scans. */
  public static final String KILL_SWITCH = "KILL_SWITCH";

  public static final String LINK_NOT_FOUND = "LINK_NOT_FOUND";
  public static final String INVALID_LINK = "INVALID_LINK";
  public static final String ACCESS_DENIED = "ACCESS_DENIED";

  private final ScanLease leases;
  private final LinkReader links;
  private final KillSwitch killSwitch;
  private final RoleAssumer roles;
  private final List<Check> checks;
  private final Clock clock;
  private final Supplier<String> attemptIds;
  private final Duration leaseDuration;
  private final Duration scanBudget;
  private final ScanLog log;

  /**
   * @param leaseDuration how long one attempt owns the scan; must exceed the Lambda timeout so a
   *     live worker never loses its lease
   * @param scanBudget how long reading may take; must leave time to write before the Lambda timeout
   *     and stay inside the 15-minute session
   */
  public RunScan(
      ScanLease leases,
      LinkReader links,
      KillSwitch killSwitch,
      RoleAssumer roles,
      List<Check> checks,
      Clock clock,
      Supplier<String> attemptIds,
      Duration leaseDuration,
      Duration scanBudget,
      ScanLog log) {
    this.leases = Objects.requireNonNull(leases);
    this.links = Objects.requireNonNull(links);
    this.killSwitch = Objects.requireNonNull(killSwitch);
    this.roles = Objects.requireNonNull(roles);
    this.checks = List.copyOf(checks);
    this.clock = Objects.requireNonNull(clock);
    this.attemptIds = Objects.requireNonNull(attemptIds);
    this.leaseDuration = Objects.requireNonNull(leaseDuration);
    this.scanBudget = Objects.requireNonNull(scanBudget);
    this.log = Objects.requireNonNull(log);
    if (scanBudget.compareTo(leaseDuration) >= 0) {
      throw new IllegalArgumentException("the scan budget must be shorter than the lease");
    }
  }

  public Disposition run(ScanRequest request) {
    Instant now = clock.instant();
    Optional<Lease> acquired =
        leases.acquire(request, attemptIds.get(), now, now.plus(leaseDuration));
    if (acquired.isEmpty()) {
      log.info(request.scanId(), "not acquired: running elsewhere, finished, or unknown");
      return Disposition.ACK;
    }
    Lease lease = acquired.get();
    try {
      return scan(request, lease, now);
    } catch (RetryableScanException e) {
      log.info(request.scanId(), "temporary failure, releasing for retry: " + e.getMessage());
      release(lease);
      return Disposition.RETRY;
    } catch (RuntimeException e) {
      // A bug or an unexpected AWS error. Retry; after three receives SQS moves the message to the
      // DLQ and the alarm fires.
      log.info(
          request.scanId(), "unexpected failure, releasing for retry: " + e.getClass().getName());
      release(lease);
      return Disposition.RETRY;
    }
  }

  private Disposition scan(ScanRequest request, Lease lease, Instant startedAt) {
    ScanTarget target;
    try {
      Optional<ScanTarget> found = links.find(request.uid(), request.linkId());
      if (found.isEmpty()) {
        return finish(lease, ScanOutcome.failed(ScanStatus.FAILED, LINK_NOT_FOUND, now()));
      }
      target = found.get();
    } catch (InvalidLinkException e) {
      log.info(request.scanId(), "invalid link: " + e.getMessage());
      return finish(lease, ScanOutcome.failed(ScanStatus.FAILED, INVALID_LINK, now()));
    }

    if (!killSwitch.scanningAllowed()) {
      return finish(lease, ScanOutcome.failed(ScanStatus.BLOCKED, KILL_SWITCH, now()));
    }

    Inventory inventory;
    try (AccountReader account = roles.assume(target)) {
      inventory = account.read(startedAt.plus(scanBudget));
    } catch (AssumeRoleDeniedException e) {
      return finish(lease, ScanOutcome.failed(ScanStatus.FAILED, ACCESS_DENIED, now()));
    }

    List<Finding> findings = new ArrayList<>();
    for (Check check : checks) {
      findings.addAll(check.evaluate(inventory));
    }
    return finish(
        lease,
        ScanOutcome.finished(findings, inventory.gaps(), CoverageNotes.forScan(inventory), now()));
  }

  private Disposition finish(Lease lease, ScanOutcome outcome) {
    if (leases.finish(lease, outcome)) {
      log.info(
          lease.scanId(),
          outcome.status()
              + outcome.failureReason().map(r -> " (" + r + ")").orElse("")
              + ": findings="
              + outcome.findings().size()
              + " bySeverity="
              + outcome.severityCounts()
              + " gaps="
              + outcome.gaps().size()
              + " notes="
              + outcome.notes().size());
    } else {
      log.info(lease.scanId(), "lease lost before finishing; the newer attempt owns the scan");
    }
    return Disposition.ACK;
  }

  private void release(Lease lease) {
    try {
      if (!leases.release(lease)) {
        log.info(lease.scanId(), "lease already taken over; nothing to release");
      }
    } catch (RuntimeException e) {
      // The lease expires on its own; the redelivery takes over then.
      log.info(lease.scanId(), "release failed: " + e.getClass().getName());
    }
  }

  private Instant now() {
    return clock.instant();
  }
}
