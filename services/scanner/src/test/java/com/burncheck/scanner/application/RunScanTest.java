package com.burncheck.scanner.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.burncheck.common.checks.CheckRegistry;
import com.burncheck.common.money.CentsRange;
import com.burncheck.common.money.UnitPrice;
import com.burncheck.common.security.UntrustedText;
import com.burncheck.scanner.application.RunScan.Disposition;
import com.burncheck.scanner.application.port.AccountReader;
import com.burncheck.scanner.application.port.AssumeRoleDeniedException;
import com.burncheck.scanner.application.port.KillSwitch;
import com.burncheck.scanner.application.port.Lease;
import com.burncheck.scanner.application.port.LinkReader;
import com.burncheck.scanner.application.port.PriceTableReader;
import com.burncheck.scanner.application.port.ReadTimings;
import com.burncheck.scanner.application.port.RetryableScanException;
import com.burncheck.scanner.application.port.RoleAssumer;
import com.burncheck.scanner.domain.CoverageGap;
import com.burncheck.scanner.domain.ExternalId;
import com.burncheck.scanner.domain.InvalidLinkException;
import com.burncheck.scanner.domain.ScanRequest;
import com.burncheck.scanner.domain.ScanStatus;
import com.burncheck.scanner.domain.ScanTarget;
import com.burncheck.scanner.domain.checks.Checks;
import com.burncheck.scanner.domain.inventory.Ec2Instance;
import com.burncheck.scanner.domain.inventory.Inventory;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.pricing.PriceTable;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class RunScanTest {

  private static final String ACCOUNT = "111122223333";
  private static final String SECRET = "test-external-id-0123456789abcdefABCDEF";
  private static final String ROLE_ARN = "arn:aws:iam::" + ACCOUNT + ":role/BurnCheckReadOnly-t1";
  private static final ScanRequest REQUEST =
      new ScanRequest(
          "uid123", "0193a1b2-7c4d-7e8f-9a0b-1c2d3e4f5a6b", "0193a1b2-7c4d-7e8f-9a0b-aaaaaaaaaaaa");
  private static final Duration LEASE = Duration.ofMinutes(11);
  private static final Duration BUDGET = Duration.ofMinutes(8);
  private static final Duration READ_TOOK = Duration.ofSeconds(2);

  private static final Instant START = Instant.parse("2026-11-23T10:00:00Z");
  private static final PriceTable T3_MICRO_PRICE =
      PriceTable.builder().put("ap-south-1", "ec2", "t3.micro", UnitPrice.ofUsd("0.0112")).build();

  private final MutableClock clock = new MutableClock(START);
  private final InMemoryScanLease leases = new InMemoryScanLease();
  private final List<String> calls = new ArrayList<>();
  private final List<String> logLines = new ArrayList<>();
  private final AtomicInteger attempts = new AtomicInteger();

  private PriceTableReader prices = regions -> PriceTable.EMPTY;
  private Optional<ScanTarget> link = Optional.of(target());
  private RuntimeException linkFailure;
  private Boolean killSwitchOff = true;
  private final Deque<RuntimeException> assumeFailures = new ArrayDeque<>();
  private Inventory inventory =
      Inventory.builder(ACCOUNT, List.of("ap-south-1"), START)
          .add(Kinds.EC2_INSTANCES, List.of(instance("i-1", "running")))
          .build();

  @AfterEach
  void logsNeverCarryTheSecretTheArnOrTheAccountId() {
    for (String line : logLines) {
      assertFalse(line.contains(SECRET), line);
      assertFalse(line.contains(ACCOUNT), line);
      assertFalse(line.contains("arn:aws"), line);
    }
  }

  @Test
  void happyPathCompletesWithPricedFindingsAndAcks() {
    leases.queue(REQUEST);
    prices = regions -> T3_MICRO_PRICE;

    assertEquals(Disposition.ACK, runScan().run(REQUEST));

    InMemoryScanLease.Row row = leases.row(REQUEST);
    assertEquals(ScanStatus.COMPLETED, row.status);
    assertEquals(1, row.outcome.findings().size());
    assertEquals("ec2-running", row.outcome.findings().get(0).checkId());
    // $0.0112 an hour for 730 hours.
    assertEquals(Optional.of(CentsRange.exactly(818)), row.outcome.findings().get(0).monthlyCost());
    assertEquals(CentsRange.exactly(818), row.outcome.burn().orElseThrow().monthly());
    // No plan was read, so the promo-credits note applies; everything was priced.
    assertEquals(
        List.of(
            CheckRegistry.S3_ACL_NOT_CHECKED,
            CheckRegistry.ELASTICACHE_SERVERLESS_NOT_CHECKED,
            CheckRegistry.EKS_OPENSEARCH_COUNT_ONLY,
            CheckRegistry.PROMO_CREDITS_NOT_CHECKED),
        row.outcome.notes());
    assertTrue(
        logLines.stream()
            .anyMatch(l -> l.endsWith("gaps=0 notes=4 burnCents=818..818 runwayDays=none")),
        logLines.toString());
  }

  @Test
  void aResourceWithoutAPriceAddsTheNoteAndNothingToTheBurn() {
    leases.queue(REQUEST);

    runScan().run(REQUEST);

    InMemoryScanLease.Row row = leases.row(REQUEST);
    assertEquals(Optional.empty(), row.outcome.findings().get(0).monthlyCost());
    assertEquals(CentsRange.ZERO, row.outcome.burn().orElseThrow().monthly());
    assertTrue(row.outcome.notes().contains(CheckRegistry.PRICE_UNAVAILABLE));
  }

  @Test
  void unreadablePricesStillFinishTheScan() {
    leases.queue(REQUEST);
    prices =
        regions -> {
          throw new IllegalStateException("dynamodb down");
        };

    assertEquals(Disposition.ACK, runScan().run(REQUEST));

    InMemoryScanLease.Row row = leases.row(REQUEST);
    assertEquals(ScanStatus.COMPLETED, row.status);
    assertTrue(row.outcome.notes().contains(CheckRegistry.PRICE_UNAVAILABLE));
    assertTrue(logLines.stream().anyMatch(l -> l.contains("prices unreadable")));
  }

  @Test
  void pricesAreReadForTheRegionsTheScanSaw() {
    leases.queue(REQUEST);
    List<List<String>> asked = new ArrayList<>();
    prices =
        regions -> {
          asked.add(List.copyOf(regions));
          return PriceTable.EMPTY;
        };

    runScan().run(REQUEST);

    assertEquals(List.of(List.of("ap-south-1")), asked);
  }

  @Test
  void logsOneTimingsLineWithPhasesAndTheSlowestServices() {
    leases.queue(REQUEST);
    runScan().run(REQUEST);

    List<String> timings = logLines.stream().filter(l -> l.contains("timings:")).toList();
    assertEquals(
        List.of(
            REQUEST.scanId()
                + " timings: total=2000ms lease=0ms link=0ms killSwitch=0ms assume=0ms read=2000ms"
                + " price=0ms checks=0ms finish=0ms regions=300ms slowest=ec2:1500ms,iam:200ms"),
        timings);
  }

  @Test
  void aBlockedScanStillLogsItsTimings() {
    leases.queue(REQUEST);
    killSwitchOff = false;
    runScan().run(REQUEST);

    assertTrue(
        logLines.stream()
            .anyMatch(l ->
                l.endsWith("timings: total=0ms lease=0ms link=0ms killSwitch=0ms finish=0ms")));
  }

  @Test
  void theKillSwitchIsReadImmediatelyBeforeAssumeRole() {
    leases.queue(REQUEST);
    runScan().run(REQUEST);
    assertEquals(List.of("link", "killSwitch", "assume", "read", "close"), calls);
  }

  @Test
  void killSwitchOnBlocksTheScanAndNeverAssumes() {
    leases.queue(REQUEST);
    killSwitchOff = false;

    assertEquals(Disposition.ACK, runScan().run(REQUEST));

    assertEquals(ScanStatus.BLOCKED, leases.row(REQUEST).status);
    assertEquals(Optional.of(RunScan.KILL_SWITCH), leases.row(REQUEST).outcome.failureReason());
    assertFalse(calls.contains("assume"));
  }

  @Test
  void anUnreadableKillSwitchFailsClosedReleasesAndRetries() {
    leases.queue(REQUEST);
    killSwitchOff = null;

    assertEquals(Disposition.RETRY, runScan().run(REQUEST));

    assertEquals(ScanStatus.QUEUED, leases.row(REQUEST).status);
    assertFalse(calls.contains("assume"));
  }

  @Test
  void accessDeniedFailsTheScanAndAcks() {
    leases.queue(REQUEST);
    assumeFailures.add(new AssumeRoleDeniedException("denied", null));

    assertEquals(Disposition.ACK, runScan().run(REQUEST));

    assertEquals(ScanStatus.FAILED, leases.row(REQUEST).status);
    assertEquals(Optional.of(RunScan.ACCESS_DENIED), leases.row(REQUEST).outcome.failureReason());
  }

  @Test
  void retryAfterThrottleReleasesThenTheRedeliveryCompletes() {
    leases.queue(REQUEST);
    assumeFailures.add(new RetryableScanException("sts throttled", null));

    assertEquals(Disposition.RETRY, runScan().run(REQUEST));
    assertEquals(ScanStatus.QUEUED, leases.row(REQUEST).status, "released for the retry");

    // SQS redelivers after the visibility timeout; the scan is free again at once.
    clock.advance(Duration.ofMinutes(60));
    assertEquals(Disposition.ACK, runScan().run(REQUEST));
    assertEquals(ScanStatus.COMPLETED, leases.row(REQUEST).status);
    assertEquals(2, calls.stream().filter("assume"::equals).count());
  }

  @Test
  void crashThenRedeliverWaitsForTheLeaseThenTakesOverAndFencesTheOldAttempt() {
    leases.queue(REQUEST);
    // Attempt A takes the lease and the Lambda dies: no release, no finish.
    Instant start = clock.instant();
    Lease crashed = leases.acquire(REQUEST, "attempt-A", start, start.plus(LEASE)).orElseThrow();

    // A redelivery while A's lease is live does nothing.
    clock.advance(Duration.ofMinutes(5));
    assertEquals(Disposition.ACK, runScan().run(REQUEST));
    assertFalse(calls.contains("assume"), "no second scan while the lease is live");
    assertEquals("attempt-A", leases.row(REQUEST).attemptId);

    // After the lease expires the next delivery takes over and completes.
    clock.advance(LEASE);
    assertEquals(Disposition.ACK, runScan().run(REQUEST));
    assertEquals(ScanStatus.COMPLETED, leases.row(REQUEST).status);

    // A's late writes are rejected: it no longer owns the scan.
    assertFalse(leases.finish(crashed, leases.row(REQUEST).outcome));
    assertFalse(leases.release(crashed));
    assertEquals(ScanStatus.COMPLETED, leases.row(REQUEST).status);
  }

  @Test
  void aDuplicateDeliveryOfAFinishedScanAcksWithoutScanning() {
    leases.queue(REQUEST);
    runScan().run(REQUEST);
    calls.clear();

    assertEquals(Disposition.ACK, runScan().run(REQUEST));
    assertTrue(calls.isEmpty(), calls.toString());
  }

  @Test
  void aMessageForAnUnknownScanAcksWithoutScanning() {
    assertEquals(Disposition.ACK, runScan().run(REQUEST));
    assertTrue(calls.isEmpty());
  }

  @Test
  void aMissingLinkFailsTheScan() {
    leases.queue(REQUEST);
    link = Optional.empty();

    assertEquals(Disposition.ACK, runScan().run(REQUEST));
    assertEquals(Optional.of(RunScan.LINK_NOT_FOUND), leases.row(REQUEST).outcome.failureReason());
    assertFalse(calls.contains("killSwitch"));
  }

  @Test
  void anInvalidLinkFailsTheScan() {
    leases.queue(REQUEST);
    linkFailure = new InvalidLinkException("role ARN is not a BurnCheckReadOnly role");

    assertEquals(Disposition.ACK, runScan().run(REQUEST));
    assertEquals(Optional.of(RunScan.INVALID_LINK), leases.row(REQUEST).outcome.failureReason());
    assertFalse(calls.contains("assume"));
  }

  @Test
  void coverageGapsMakeTheScanPartialNotFailed() {
    leases.queue(REQUEST);
    inventory =
        Inventory.builder(ACCOUNT, List.of("ap-south-1", "eu-west-1"), START)
            .add(Kinds.EC2_INSTANCES, List.of(instance("i-1", "running")))
            .gap(new CoverageGap("eu-west-1", "ec2", CoverageGap.Reason.THROTTLED))
            .build();

    runScan().run(REQUEST);

    assertEquals(ScanStatus.PARTIAL, leases.row(REQUEST).status);
    assertEquals(1, leases.row(REQUEST).outcome.gaps().size());
    assertEquals(1, leases.row(REQUEST).outcome.findings().size());
  }

  @Test
  void anUnexpectedErrorReleasesAndRetries() {
    leases.queue(REQUEST);
    assumeFailures.add(new IllegalStateException("bug"));

    assertEquals(Disposition.RETRY, runScan().run(REQUEST));
    assertEquals(ScanStatus.QUEUED, leases.row(REQUEST).status);
  }

  @Test
  void theScanBudgetMustBeShorterThanTheLease() {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new RunScan(
                leases,
                (u, l) -> link,
                () -> true,
                t -> null,
                regions -> PriceTable.EMPTY,
                Checks.ALL,
                clock,
                () -> "a",
                LEASE,
                LEASE,
                (s, m) -> {}));
  }

  private RunScan runScan() {
    LinkReader links =
        (uid, linkId) -> {
          calls.add("link");
          if (linkFailure != null) {
            throw linkFailure;
          }
          return link;
        };
    KillSwitch killSwitch =
        () -> {
          calls.add("killSwitch");
          if (killSwitchOff == null) {
            throw new RetryableScanException("kill switch unreadable", null);
          }
          return killSwitchOff;
        };
    RoleAssumer roles =
        target -> {
          calls.add("assume");
          if (!assumeFailures.isEmpty()) {
            throw assumeFailures.pop();
          }
          return new AccountReader() {
            @Override
            public Inventory read(Instant deadline) {
              calls.add("read");
              clock.advance(READ_TOOK);
              return inventory;
            }

            @Override
            public ReadTimings timings() {
              return new ReadTimings(
                  Duration.ofMillis(300),
                  java.util.Map.of("ec2", Duration.ofMillis(1500), "iam", Duration.ofMillis(200)));
            }

            @Override
            public void close() {
              calls.add("close");
            }
          };
        };
    Supplier<String> ids = () -> "attempt-" + attempts.incrementAndGet();
    return new RunScan(
        leases,
        links,
        killSwitch,
        roles,
        prices,
        Checks.ALL,
        clock,
        ids,
        LEASE,
        BUDGET,
        (scanId, message) -> logLines.add(scanId + " " + message));
  }

  private static ScanTarget target() {
    return new ScanTarget("uid123", REQUEST.linkId(), ACCOUNT, ROLE_ARN, ExternalId.of(SECRET));
  }

  private static Ec2Instance instance(String id, String state) {
    return new Ec2Instance(
        "ap-south-1", id, UntrustedText.of("box"), "t3.micro", state, Optional.empty(), List.of());
  }

  static final class MutableClock extends Clock {
    private Instant now;

    MutableClock(Instant now) {
      this.now = now;
    }

    void advance(Duration duration) {
      now = now.plus(duration);
    }

    @Override
    public Instant instant() {
      return now;
    }

    @Override
    public java.time.ZoneId getZone() {
      return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(java.time.ZoneId zone) {
      return this;
    }
  }
}
