package com.burncheck.scanner.application;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.burncheck.common.money.UnitPrice;
import com.burncheck.scanner.application.port.PriceSource;
import com.burncheck.scanner.application.port.PriceTableStore;
import com.burncheck.scanner.domain.pricing.PriceProduct;
import com.burncheck.scanner.domain.pricing.PriceQuery;
import com.burncheck.scanner.domain.pricing.PriceTable;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class RefreshPricesTest {

  private static final Instant NOW = Instant.parse("2026-12-07T02:00:00Z");

  private final Map<String, Map<String, UnitPrice>> written = new ConcurrentHashMap<>();
  private final PriceTableStore store =
      new PriceTableStore() {
        @Override
        public void write(
            String region, String service, Map<String, UnitPrice> prices, Instant at) {
          assertEquals(NOW, at);
          written.put(region + "|" + service, prices);
        }

        @Override
        public PriceTable read(Collection<String> regions) {
          throw new UnsupportedOperationException();
        }
      };

  /** Two queries for "a" (the second fails in eu-west-1), one for "b". */
  private static final List<PriceQuery> QUERIES =
      List.of(
          new PriceQuery("a", "A1", Map.of(), p -> Optional.of(p.attribute("k"))),
          new PriceQuery("a", "A2", Map.of(), p -> Optional.of(p.attribute("k"))),
          new PriceQuery("b", "B", Map.of(), p -> Optional.empty()));

  @Test
  void aServiceIsWrittenOnlyWhenAllItsQueriesSucceed() {
    PriceSource source =
        (code, region, filters) -> {
          if (code.equals("A2") && region.equals("eu-west-1")) {
            throw new IllegalStateException("throttled");
          }
          return List.of(product(code.equals("A1") ? "x" : "y", "0.01"));
        };

    RefreshPrices.Result result = refresh(source).run(List.of("ap-south-1", "eu-west-1"));

    assertEquals(
        Map.of("x", UnitPrice.ofUsd("0.01"), "y", UnitPrice.ofUsd("0.01")),
        written.get("ap-south-1|a"));
    assertEquals(null, written.get("eu-west-1|a"), "keeps last week's item");
    assertEquals(List.of("eu-west-1|a|IllegalStateException"), result.failed());
    assertEquals(1, result.retried());
    assertEquals(1, result.written());
    // "b" maps nothing to a key in either region: not offered, not written.
    assertEquals(2, result.notOffered());
  }

  @Test
  void aThrottledPairSucceedsOnTheRetryPassAndIsNotReported() {
    java.util.Set<String> throttledOnce = ConcurrentHashMap.newKeySet();
    PriceSource source =
        (code, region, filters) -> {
          if (code.equals("A1") && region.equals("us-east-1") && throttledOnce.add(region)) {
            throw new IllegalStateException("ThrottlingException");
          }
          return List.of(product("x", "0.01"));
        };

    RefreshPrices.Result result = refresh(source).run(List.of("ap-south-1", "us-east-1"));

    assertEquals(List.of(), result.failed());
    assertEquals(1, result.retried());
    assertEquals(Map.of("x", UnitPrice.ofUsd("0.01")), written.get("us-east-1|a"));
    assertEquals(2, result.written());
  }

  @Test
  void theRetryPassRunsAfterTheParallelPassOnePairAtATime() {
    List<String> calls = java.util.Collections.synchronizedList(new java.util.ArrayList<>());
    AtomicInteger inFlight = new AtomicInteger();
    AtomicInteger retryPeak = new AtomicInteger();
    java.util.Set<String> failedOnce = ConcurrentHashMap.newKeySet();
    PriceSource source =
        (code, region, filters) -> {
          int now = inFlight.incrementAndGet();
          try {
            boolean firstTry = failedOnce.add(code + region);
            if (!firstTry) {
              retryPeak.accumulateAndGet(now, Math::max);
            }
            if (code.equals("A1")) {
              calls.add((firstTry ? "first " : "retry ") + region);
            }
            if (code.equals("A1") && firstTry) {
              throw new IllegalStateException("ThrottlingException");
            }
            return List.of(product("x", "0.01"));
          } finally {
            inFlight.decrementAndGet();
          }
        };

    RefreshPrices.Result result = refresh(source).run(List.of("r1", "r2", "r3"));

    assertEquals(List.of(), result.failed());
    assertEquals(3, result.retried());
    int lastFirst = -1;
    int firstRetry = Integer.MAX_VALUE;
    for (int i = 0; i < calls.size(); i++) {
      if (calls.get(i).startsWith("first ")) {
        lastFirst = i;
      } else {
        firstRetry = Math.min(firstRetry, i);
      }
    }
    assertEquals(true, lastFirst < firstRetry, "every retry comes after the parallel pass");
    assertEquals(1, retryPeak.get(), "retries run one at a time");
  }

  @Test
  void twoProductsForOneKeyKeepTheHigherPrice() {
    PriceSource source =
        (code, region, filters) ->
            code.equals("A1")
                ? List.of(product("x", "0.02"), product("x", "0.05"), product("x", "0.03"))
                : List.of();

    refresh(source).run(List.of("ap-south-1"));

    assertEquals(Map.of("x", UnitPrice.ofUsd("0.05")), written.get("ap-south-1|a"));
  }

  @Test
  void neverReadsMoreRegionsAtOnceThanTheLimit() {
    AtomicInteger inFlight = new AtomicInteger();
    AtomicInteger peak = new AtomicInteger();
    PriceSource source =
        (code, region, filters) -> {
          int now = inFlight.incrementAndGet();
          peak.accumulateAndGet(now, Math::max);
          try {
            Thread.sleep(5);
          } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
          } finally {
            inFlight.decrementAndGet();
          }
          return List.of(product("x", "0.01"));
        };

    refresh(source).run(List.of("r1", "r2", "r3", "r4", "r5", "r6", "r7", "r8", "r9", "r10"));

    assertEquals(true, peak.get() <= RefreshPrices.PARALLEL_REGIONS, "peak " + peak.get());
    assertEquals(10, written.keySet().stream().filter(k -> k.endsWith("|a")).count());
  }

  private RefreshPrices refresh(PriceSource source) {
    return new RefreshPrices(source, store, QUERIES, Clock.fixed(NOW, ZoneOffset.UTC));
  }

  private static PriceProduct product(String key, String usd) {
    return new PriceProduct(Map.of("k", key), "Hrs", usd);
  }
}
