package com.burncheck.scanner.adapters.aws;

import com.burncheck.scanner.adapters.collectors.Collector;
import com.burncheck.scanner.application.port.AccountReader;
import com.burncheck.scanner.application.port.ReadTimings;
import com.burncheck.scanner.application.port.RetryableScanException;
import com.burncheck.scanner.domain.CoverageGap;
import com.burncheck.scanner.domain.inventory.Inventory;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.ec2.model.Region;

/**
 * Reads one account through one session: list the enabled regions, then run every global collector
 * once and every regional collector in every region, in parallel on virtual threads.
 *
 * <ul>
 *   <li>At most {@link #MAX_PARALLEL} calls run at once per scan, on top of the SDK's adaptive
 *       retry, so one account is never flooded.
 *   <li>A collector that throws becomes a coverage gap for its region and service; the scan goes on
 *       (SPEC: a failed region returns partial results, not a failed scan).
 *   <li>Work not finished by the deadline becomes a TIMEOUT gap.
 * </ul>
 */
public final class AwsAccountReader implements AccountReader {

  /** Global services and the region list are read here: always enabled in every account. */
  public static final String CONTROL_REGION = "us-east-1";

  static final int MAX_PARALLEL = 8;

  private final AwsClients clients;
  private final String accountId;
  private final List<Collector<?>> global;
  private final List<Collector<?>> regional;
  private final Clock clock;
  private volatile ReadTimings timings = ReadTimings.NONE;

  public AwsAccountReader(
      AwsClients clients,
      String accountId,
      List<Collector<?>> global,
      List<Collector<?>> regional,
      Clock clock) {
    this.clients = Objects.requireNonNull(clients);
    this.accountId = Objects.requireNonNull(accountId);
    this.global = List.copyOf(global);
    this.regional = List.copyOf(regional);
    this.clock = Objects.requireNonNull(clock);
  }

  @Override
  public Inventory read(Instant deadline) {
    Instant regionsStarted = clock.instant();
    List<String> regions = enabledRegions();
    Duration regionsTook = Duration.between(regionsStarted, clock.instant());
    Map<String, Duration> byService = new ConcurrentHashMap<>();
    Inventory.Builder inventory = Inventory.builder(accountId, regions, clock.instant());

    List<Task<?>> tasks = new ArrayList<>();
    global.forEach(c -> tasks.add(new Task<>(c, CONTROL_REGION, CoverageGap.GLOBAL)));
    for (String region : regions) {
      regional.forEach(c -> tasks.add(new Task<>(c, region, region)));
    }

    Semaphore permits = new Semaphore(MAX_PARALLEL);
    ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    try {
      List<Future<List<?>>> futures = new ArrayList<>();
      for (Task<?> task : tasks) {
        futures.add(executor.submit(() -> task.run(clients, permits, deadline, clock, byService)));
      }
      for (int i = 0; i < tasks.size(); i++) {
        collectResult(tasks.get(i), futures.get(i), deadline, inventory);
      }
    } finally {
      // Do not wait for timed-out calls; their results are discarded.
      executor.shutdownNow();
    }
    timings = new ReadTimings(regionsTook, byService);
    return inventory.build();
  }

  private List<String> enabledRegions() {
    try {
      return clients
          .ec2(CONTROL_REGION)
          .describeRegions(r -> r.allRegions(false))
          .regions()
          .stream()
          .map(Region::regionName)
          .sorted()
          .toList();
    } catch (SdkException e) {
      // Without the region list nothing can be scanned; retry the whole scan later.
      throw new RetryableScanException("could not list regions (" + GapReasons.of(e) + ")", null);
    }
  }

  private void collectResult(
      Task<?> task, Future<List<?>> future, Instant deadline, Inventory.Builder inventory) {
    long waitMillis = Math.max(0, Duration.between(clock.instant(), deadline).toMillis());
    try {
      List<?> items = future.get(waitMillis, TimeUnit.MILLISECONDS);
      add(inventory, task.collector(), items);
    } catch (TimeoutException e) {
      future.cancel(true);
      inventory.gap(task.gap(CoverageGap.Reason.TIMEOUT));
    } catch (ExecutionException e) {
      Throwable cause = e.getCause();
      inventory.gap(
          task.gap(
              cause instanceof DeadlinePassed ? CoverageGap.Reason.TIMEOUT : GapReasons.of(cause)));
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      inventory.gap(task.gap(CoverageGap.Reason.TIMEOUT));
    }
  }

  private static <T> void add(Inventory.Builder inventory, Collector<T> collector, List<?> items) {
    inventory.add(collector.kind(), items.stream().map(collector.kind().type()::cast).toList());
  }

  @Override
  public ReadTimings timings() {
    return timings;
  }

  @Override
  public void close() {
    clients.close();
  }

  /** One collector in one region. */
  private record Task<T>(Collector<T> collector, String region, String gapRegion) {

    List<?> run(
        AwsClients clients,
        Semaphore permits,
        Instant deadline,
        Clock clock,
        Map<String, Duration> byService)
        throws InterruptedException {
      permits.acquire();
      try {
        Instant started = clock.instant();
        if (!started.isBefore(deadline)) {
          throw new DeadlinePassed();
        }
        try {
          return collector.collect(clients, region);
        } finally {
          byService.merge(
              collector.kind().service(),
              Duration.between(started, clock.instant()),
              Duration::plus);
        }
      } finally {
        permits.release();
      }
    }

    CoverageGap gap(CoverageGap.Reason reason) {
      return new CoverageGap(gapRegion, collector.kind().service(), reason);
    }
  }

  /** The scan budget ran out before this task started. */
  private static final class DeadlinePassed extends RuntimeException {
    private static final long serialVersionUID = 1L;

    DeadlinePassed() {
      super(null, null, false, false);
    }
  }
}
