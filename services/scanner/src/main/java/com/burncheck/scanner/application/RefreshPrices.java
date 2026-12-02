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

  static final int PARALLEL_REGIONS = 4;

  /** What one run did, for its log line. */
  public record Result(int written, int notOffered, List<String> failed) {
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

    List<String> failed = Collections.synchronizedList(new ArrayList<>());
    int[] counts = new int[2];
    Semaphore permits = new Semaphore(PARALLEL_REGIONS);
    try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
      List<Future<int[]>> futures = new ArrayList<>();
      for (String region : regions) {
        futures.add(
            executor.submit(() -> {
              permits.acquire();
              try {
                return refreshRegion(region, byService, fetchedAt, failed);
              } finally {
                permits.release();
              }
            }));
      }
      for (Future<int[]> future : futures) {
        int[] c = future.get();
        counts[0] += c[0];
        counts[1] += c[1];
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("pricing job interrupted", e);
    } catch (ExecutionException e) {
      throw new IllegalStateException("pricing job failed", e.getCause());
    }
    List<String> sorted = new ArrayList<>(failed);
    Collections.sort(sorted);
    return new Result(counts[0], counts[1], sorted);
  }

  private int[] refreshRegion(
      String region,
      Map<String, List<PriceQuery>> byService,
      Instant fetchedAt,
      List<String> failed) {
    int written = 0;
    int notOffered = 0;
    for (Map.Entry<String, List<PriceQuery>> service : byService.entrySet()) {
      Map<String, UnitPrice> prices;
      try {
        prices = prices(region, service.getValue());
      } catch (RuntimeException e) {
        failed.add(region + "|" + service.getKey() + "|" + e.getClass().getSimpleName());
        continue;
      }
      if (prices.isEmpty()) {
        notOffered++;
        continue;
      }
      store.write(region, service.getKey(), prices, fetchedAt);
      written++;
    }
    return new int[] {written, notOffered};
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
