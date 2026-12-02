package com.burncheck.scanner.adapters.aws;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.burncheck.scanner.adapters.collectors.Collector;
import com.burncheck.scanner.application.port.RetryableScanException;
import com.burncheck.scanner.domain.CoverageGap;
import com.burncheck.scanner.domain.CoverageGap.Reason;
import com.burncheck.scanner.domain.inventory.Inventory;
import com.burncheck.scanner.domain.inventory.ResourceKind;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.ec2.Ec2Client;
import software.amazon.awssdk.services.ec2.model.DescribeRegionsRequest;
import software.amazon.awssdk.services.ec2.model.DescribeRegionsResponse;
import software.amazon.awssdk.services.ec2.model.Region;

class AwsAccountReaderTest {

  private static final ResourceKind<String> GLOBAL_KIND =
      new ResourceKind<>("test.global", "iam", true, String.class);
  private static final ResourceKind<String> REGIONAL_KIND =
      new ResourceKind<>("test.regional", "ec2", false, String.class);

  private final StubClients clients = new StubClients();
  private final Clock clock = Clock.fixed(Instant.parse("2026-11-23T10:00:00Z"), ZoneOffset.UTC);
  private final Instant deadline = clock.instant().plus(Duration.ofMinutes(8));

  AwsAccountReaderTest() {
    clients.ec2.put(
        AwsAccountReader.CONTROL_REGION, regions("us-east-1", "ap-south-1", "eu-west-1"));
  }

  @Test
  void runsGlobalCollectorsOnceAndRegionalOnesInEveryEnabledRegion() {
    Set<String> regionalCalls = ConcurrentHashMap.newKeySet();
    AtomicInteger globalCalls = new AtomicInteger();

    Inventory inventory =
        reader(
                List.of(
                    collector(GLOBAL_KIND, region -> List.of("g" + globalCalls.incrementAndGet()))),
                List.of(
                    collector(
                        REGIONAL_KIND,
                        region -> {
                          regionalCalls.add(region);
                          return List.of("r-" + region);
                        })))
            .read(deadline);

    assertEquals(1, globalCalls.get());
    assertEquals(Set.of("us-east-1", "ap-south-1", "eu-west-1"), regionalCalls);
    assertEquals(List.of("ap-south-1", "eu-west-1", "us-east-1"), inventory.regions());
    assertEquals(3, inventory.all(REGIONAL_KIND).size());
    assertTrue(inventory.gaps().isEmpty());
    assertEquals("111122223333", inventory.accountId());
  }

  @Test
  void aFailingRegionBecomesAGapAndTheRestStillCount() {
    Inventory inventory =
        reader(
                List.of(
                    collector(
                        GLOBAL_KIND,
                        region -> {
                          throw StubClients.error(403, "AccessDenied");
                        })),
                List.of(
                    collector(
                        REGIONAL_KIND,
                        region -> {
                          if (region.equals("eu-west-1")) {
                            throw StubClients.error(400, "RequestLimitExceeded");
                          }
                          return List.of(region);
                        })))
            .read(deadline);

    assertEquals(
        List.of("ap-south-1", "us-east-1"),
        inventory.all(REGIONAL_KIND).stream().sorted().toList());
    assertTrue(inventory.wasCollected(REGIONAL_KIND));
    assertFalse(inventory.wasCollected(GLOBAL_KIND));
    assertEquals(
        Set.of(
            new CoverageGap("global", "iam", Reason.ACCESS_DENIED),
            new CoverageGap("eu-west-1", "ec2", Reason.THROTTLED)),
        Set.copyOf(inventory.gaps()));
  }

  @Test
  void workStillRunningAtTheDeadlineBecomesATimeoutGap() {
    CountDownLatch never = new CountDownLatch(1);
    Clock real = Clock.systemUTC();
    AwsAccountReader reader =
        new AwsAccountReader(
            clients,
            "111122223333",
            List.of(),
            List.of(
                collector(
                    REGIONAL_KIND,
                    region -> {
                      try {
                        never.await();
                      } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                      }
                      return List.of(region);
                    })),
            real);

    Inventory inventory = reader.read(real.instant().plusMillis(200));

    assertEquals(3, inventory.gaps().size());
    inventory.gaps().forEach(gap -> assertEquals(Reason.TIMEOUT, gap.reason()));
    assertFalse(inventory.wasCollected(REGIONAL_KIND));
  }

  @Test
  void workNotStartedBeforeTheDeadlineIsATimeoutGapAndNeverCallsAws() {
    AtomicInteger calls = new AtomicInteger();
    Inventory inventory =
        reader(
                List.of(),
                List.of(
                    collector(
                        REGIONAL_KIND,
                        region -> {
                          calls.incrementAndGet();
                          return List.of();
                        })))
            .read(clock.instant());

    assertEquals(0, calls.get());
    assertEquals(3, inventory.gaps().size());
    inventory.gaps().forEach(gap -> assertEquals(Reason.TIMEOUT, gap.reason()));
  }

  @Test
  void neverRunsMoreThanEightCollectorsAtOnce() {
    clients.ec2.put(
        AwsAccountReader.CONTROL_REGION,
        regions(
            "r01", "r02", "r03", "r04", "r05", "r06", "r07", "r08", "r09", "r10", "r11", "r12",
            "r13", "r14", "r15", "r16", "r17", "r18", "r19", "r20"));
    AtomicInteger running = new AtomicInteger();
    AtomicInteger peak = new AtomicInteger();

    reader(
            List.of(),
            List.of(
                collector(
                    REGIONAL_KIND,
                    region -> {
                      peak.accumulateAndGet(running.incrementAndGet(), Math::max);
                      try {
                        Thread.sleep(20);
                      } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                      }
                      running.decrementAndGet();
                      return List.of(region);
                    })))
        .read(deadline);

    assertTrue(peak.get() <= AwsAccountReader.MAX_PARALLEL, "peak " + peak.get());
  }

  @Test
  void withoutTheRegionListTheScanIsRetried() {
    clients.ec2.put(
        AwsAccountReader.CONTROL_REGION,
        new StubEc2() {
          @Override
          public DescribeRegionsResponse describeRegions(DescribeRegionsRequest request) {
            throw StubClients.error(503, "Unavailable");
          }
        });
    assertThrows(RetryableScanException.class, () -> reader(List.of(), List.of()).read(deadline));
  }

  @Test
  void timingsSumCallTimePerServiceAcrossRegions() {
    TickingClock ticking = new TickingClock(clock.instant(), Duration.ofMillis(5));
    AwsAccountReader reader =
        new AwsAccountReader(
            clients,
            "111122223333",
            List.of(collector(GLOBAL_KIND, region -> List.of("g"))),
            List.of(collector(REGIONAL_KIND, region -> List.of("r"))),
            ticking);
    assertEquals(com.burncheck.scanner.application.port.ReadTimings.NONE, reader.timings());

    reader.read(deadline.plus(Duration.ofDays(1)));

    var timings = reader.timings();
    assertEquals(Set.of("iam", "ec2"), timings.byService().keySet());
    // Tasks share the clock across threads, so only lower bounds are exact: each task's two reads
    // are at least one tick apart, and ec2 ran in 3 regions.
    assertTrue(timings.byService().get("iam").compareTo(Duration.ofMillis(5)) >= 0);
    assertTrue(timings.byService().get("ec2").compareTo(Duration.ofMillis(15)) >= 0);
    // The region list is read before any task starts.
    assertEquals(Duration.ofMillis(5), timings.regions());
  }

  /** Every read of the clock moves it forward by one tick. */
  private static final class TickingClock extends Clock {
    private final java.util.concurrent.atomic.AtomicLong ticks =
        new java.util.concurrent.atomic.AtomicLong();
    private final Instant start;
    private final Duration tick;

    TickingClock(Instant start, Duration tick) {
      this.start = start;
      this.tick = tick;
    }

    @Override
    public Instant instant() {
      return start.plus(tick.multipliedBy(ticks.getAndIncrement()));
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

  @Test
  void closingTheReaderClosesItsClients() {
    reader(List.of(), List.of()).close();
    assertTrue(clients.closed);
  }

  private AwsAccountReader reader(List<Collector<?>> global, List<Collector<?>> regional) {
    return new AwsAccountReader(clients, "111122223333", global, regional, clock);
  }

  private static <T> Collector<T> collector(
      ResourceKind<T> kind, java.util.function.Function<String, List<T>> body) {
    return new Collector<>() {
      @Override
      public ResourceKind<T> kind() {
        return kind;
      }

      @Override
      public List<T> collect(AwsClients clients, String region) {
        return body.apply(region);
      }
    };
  }

  private static Ec2Client regions(String... names) {
    return new StubEc2() {
      @Override
      public DescribeRegionsResponse describeRegions(DescribeRegionsRequest request) {
        assertEquals(Boolean.FALSE, request.allRegions(), "enabled regions only");
        return DescribeRegionsResponse.builder()
            .regions(
                java.util.Arrays.stream(names)
                    .map(n -> Region.builder().regionName(n).build())
                    .toList())
            .build();
      }
    };
  }

  /** An Ec2Client whose every call fails unless a test overrides it. */
  static class StubEc2 implements Ec2Client {
    @Override
    public String serviceName() {
      return "ec2";
    }

    @Override
    public void close() {}
  }
}
