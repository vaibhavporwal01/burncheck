package com.burncheck.scanner.application;

import com.burncheck.common.money.UnitPrice;
import com.burncheck.scanner.application.port.PriceSource;
import com.burncheck.scanner.application.port.PriceTableStore;
import com.burncheck.scanner.domain.pricing.PriceProduct;
import com.burncheck.scanner.domain.pricing.PriceQuery;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * The weekly pricing job: for every region, run each service's Price List queries and replace that
 * service's prices on the price table.
 *
 * <ul>
 *   <li>A service is written only when all of its queries succeeded, so a failed page never leaves
 *       a half-filled price list; last week's item stays until the next good run.
 *   <li>A service with no products in a region (not offered there) is not written.
 *   <li>At most {@link #PARALLEL_REGIONS} regions are read at once, to stay polite to the Price
 *       List.
 *   <li>If two products map to one key, the higher price wins, so an estimate is never too low.
 * </ul>
 */
public final class RefreshPrices {

  /** Two at a time: four hit Price List throttling on dev (2026-12-02, NOTES prompt 10a). */
  static final int PARALLEL_REGIONS = 2;

  /**
   * What one run did, for its log line.
   *
   * @param retried region and service pairs that failed once and were tried again
   * @param failed pairs that still failed after the retry pass
   */
  public record Result(int written, int notOffered, int retried, List<String> failed) {
    public Result {
      failed = List.copyOf(failed);
    }
  }

  private final PriceSource source;
  private final PriceTableStore store;
  private final List<PriceQuery> queries;
  private final Clock clock;

  public RefreshPrices(
      PriceSource source, PriceTableStore store, List<PriceQuery> queries, Clock clock) {
    this.source = Objects.requireNonNull(source);
    this.store = Objects.requireNonNull(store);
    this.queries = List.copyOf(queries);
    this.clock = Objects.requireNonNull(clock);
  }

  public Result run(List<String> regions) {
    Instant fetchedAt = clock.instant();
    Map<String, List<PriceQuery>> byService = new LinkedHashMap<>();
    queries.forEach(q -> byService.computeIfAbsent(q.service(), s -> new ArrayList<>()).add(q));

    List<Failure> failures = Collections.synchronizedList(new ArrayList<>());
    AtomicInteger written = new AtomicInteger();
    AtomicInteger notOffered = new AtomicInteger();
    Semaphore permits = new Semaphore(PARALLEL_REGIONS);
    try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
      List<Future<?>> futures = new ArrayList<>();
      for (String region : regions) {
        futures.add(
            executor.submit(() -> {
              permits.acquire();
              try {
                for (Map.Entry<String, List<PriceQuery>> service : byService.entrySet()) {
                  refresh(
                          region,
                          service.getKey(),
                          service.getValue(),
                          fetchedAt,
                          written,
                          notOffered)
                      .ifPresent(failures::add);
                }
                return null;
              } finally {
                permits.release();
              }
            }));
      }
      for (Future<?> future : futures) {
        future.get();
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("pricing job interrupted", e);
    } catch (ExecutionException e) {
      throw new IllegalStateException("pricing job failed", e.getCause());
    }

    // One retry pass, one pair at a time, once the parallel load is over: throttling is the usual
    // cause, and a quiet second try clears it. Only what still fails is reported.
    List<Failure> first = new ArrayList<>(failures);
    first.sort(Comparator.comparing(Failure::id));
    List<String> failed = new ArrayList<>();
    for (Failure failure : first) {
      refresh(
              failure.region(),
              failure.service(),
              byService.get(failure.service()),
              fetchedAt,
              written,
              notOffered)
          .ifPresent(still -> failed.add(still.id()));
    }
    return new Result(written.get(), notOffered.get(), first.size(), failed);
  }

  /** One service in one region: written, not offered there, or a failure to retry. */
  private Optional<Failure> refresh(
      String region,
      String service,
      List<PriceQuery> serviceQueries,
      Instant fetchedAt,
      AtomicInteger written,
      AtomicInteger notOffered) {
    Map<String, UnitPrice> prices;
    try {
      prices = prices(region, serviceQueries);
    } catch (RuntimeException e) {
      return Optional.of(new Failure(region, service, e.getClass().getSimpleName()));
    }
    if (prices.isEmpty()) {
      notOffered.incrementAndGet();
    } else {
      store.write(region, service, prices, fetchedAt);
      written.incrementAndGet();
    }
    return Optional.empty();
  }

  private record Failure(String region, String service, String reason) {
    String id() {
      return region + "|" + service + "|" + reason;
    }
  }

  private Map<String, UnitPrice> prices(String region, List<PriceQuery> serviceQueries) {
    Map<String, UnitPrice> prices = new HashMap<>();
    for (PriceQuery query : serviceQueries) {
      for (PriceProduct product : source.products(query.serviceCode(), region, query.filters())) {
        Optional<String> key = query.keyFor(product);
        if (key.isEmpty()) {
          continue;
        }
        UnitPrice price = UnitPrice.ofUsd(product.usd());
        prices.merge(key.get(), price, (a, b) -> a.nanoUsd() >= b.nanoUsd() ? a : b);
      }
    }
    return prices;
  }
}
