package com.burncheck.scanner.application;

import com.burncheck.scanner.application.port.AccountReader;
import com.burncheck.scanner.application.port.AssumeRoleDeniedException;
import com.burncheck.scanner.application.port.KillSwitch;
import com.burncheck.scanner.application.port.Lease;
import com.burncheck.scanner.application.port.LinkReader;
import com.burncheck.scanner.application.port.PriceTableReader;
import com.burncheck.scanner.application.port.ReadTimings;
import com.burncheck.scanner.application.port.RetryableScanException;
import com.burncheck.scanner.application.port.RoleAssumer;
import com.burncheck.scanner.application.port.ScanLease;
import com.burncheck.scanner.domain.CoverageNotes;
import com.burncheck.scanner.domain.InvalidLinkException;
import com.burncheck.scanner.domain.ScanOutcome;
import com.burncheck.scanner.domain.ScanRequest;
import com.burncheck.scanner.domain.ScanStatus;
import com.burncheck.scanner.domain.ScanTarget;
import com.burncheck.scanner.domain.checks.Check;
import com.burncheck.scanner.domain.checks.ScanEvaluation;
import com.burncheck.scanner.domain.inventory.Inventory;
import com.burncheck.scanner.domain.pricing.PriceTable;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
 *   <li>Assume the student's role once, read every region.
 *   <li>Read the price table, run every check with prices, add up the burn and project the runway.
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
  private final PriceTableReader prices;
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
      PriceTableReader prices,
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
    this.prices = Objects.requireNonNull(prices);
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
    Timings timings = new Timings(now);
    Optional<Lease> acquired =
        leases.acquire(request, attemptIds.get(), now, now.plus(leaseDuration));
    if (acquired.isEmpty()) {
      log.info(request.scanId(), "not acquired: running elsewhere, finished, or unknown");
      return Disposition.ACK;
    }
    timings.lap("lease");
    Lease lease = acquired.get();
    try {
      return scan(request, lease, now, timings);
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

  private Disposition scan(ScanRequest request, Lease lease, Instant startedAt, Timings timings) {
    ScanTarget target;
    try {
      Optional<ScanTarget> found = links.find(request.uid(), request.linkId());
      timings.lap("link");
      if (found.isEmpty()) {
        return finish(lease, ScanOutcome.failed(ScanStatus.FAILED, LINK_NOT_FOUND, now()), timings);
      }
      target = found.get();
    } catch (InvalidLinkException e) {
      log.info(request.scanId(), "invalid link: " + e.getMessage());
      return finish(lease, ScanOutcome.failed(ScanStatus.FAILED, INVALID_LINK, now()), timings);
    }

    boolean allowed = killSwitch.scanningAllowed();
    timings.lap("killSwitch");
    if (!allowed) {
      return finish(lease, ScanOutcome.failed(ScanStatus.BLOCKED, KILL_SWITCH, now()), timings);
    }

    AccountReader session;
    try {
      session = roles.assume(target);
    } catch (AssumeRoleDeniedException e) {
      timings.lap("assume");
      return finish(lease, ScanOutcome.failed(ScanStatus.FAILED, ACCESS_DENIED, now()), timings);
    }
    timings.lap("assume");
    Inventory inventory;
    try (AccountReader account = session) {
      inventory = account.read(startedAt.plus(scanBudget));
      timings.read(account.timings());
    }
    timings.lap("read");

    PriceTable table = prices(request, inventory.regions());
    timings.lap("price");
    ScanEvaluation evaluation = ScanEvaluation.run(checks, inventory, table);
    timings.lap("checks");
    return finish(
        lease,
        ScanOutcome.finished(
            evaluation.findings(),
            inventory.gaps(),
            CoverageNotes.forScan(inventory, evaluation.unpriced()),
            Optional.of(new ScanOutcome.Burn(evaluation.burnMonthly(), evaluation.runway())),
            now()),
        timings);
  }

  /**
   * The price table for these regions. If it cannot be read the scan still finishes, unpriced, with
   * the price-unavailable note: a missing estimate is better than a missing scan.
   */
  private PriceTable prices(ScanRequest request, List<String> regions) {
    try {
      return prices.read(regions);
    } catch (RuntimeException e) {
      log.info(request.scanId(), "prices unreadable, scanning without: " + e.getClass().getName());
      return PriceTable.EMPTY;
    }
  }

  private Disposition finish(Lease lease, ScanOutcome outcome, Timings timings) {
    boolean finished = leases.finish(lease, outcome);
    timings.lap("finish");
    log.info(lease.scanId(), timings.line());
    if (finished) {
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
              + outcome.notes().size()
              + outcome
                  .burn()
                  .map(b ->
                      " burnCents="
                          + b.monthly().low()
                          + ".."
                          + b.monthly().high()
                          + " runwayDays="
                          + b.runway().daysLeft().map(String::valueOf).orElse("none"))
                  .orElse(""));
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

  /**
   * Phase durations for one scan, logged as one line: phase names, milliseconds and service names
   * only (CLAUDE.md security rule 4).
   */
  private final class Timings {
    private final Instant started;
    private final Map<String, Duration> phases = new LinkedHashMap<>();
    private Instant mark;
    private ReadTimings read = ReadTimings.NONE;

    Timings(Instant started) {
      this.started = started;
      this.mark = started;
    }

    void lap(String phase) {
      Instant at = now();
      phases.put(phase, Duration.between(mark, at));
      mark = at;
    }

    void read(ReadTimings timings) {
      this.read = timings;
    }

    String line() {
      StringBuilder line =
          new StringBuilder("timings: total=")
              .append(Duration.between(started, mark).toMillis())
              .append("ms");
      phases.forEach((phase, took) ->
          line.append(' ').append(phase).append('=').append(took.toMillis()).append("ms"));
      if (!read.byService().isEmpty()) {
        line.append(" regions=")
            .append(read.regions().toMillis())
            .append("ms slowest=")
            .append(read.slowest(3));
      }
      return line.toString();
    }
  }
}
