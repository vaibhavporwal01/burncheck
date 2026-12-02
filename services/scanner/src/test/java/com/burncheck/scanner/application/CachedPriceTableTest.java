package com.burncheck.scanner.application;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.burncheck.scanner.application.RunScanTest.MutableClock;
import com.burncheck.scanner.domain.pricing.PriceTable;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class CachedPriceTableTest {

  private final MutableClock clock = new MutableClock(Instant.parse("2026-12-02T10:00:00Z"));
  private final List<List<String>> reads = new ArrayList<>();
  private final CachedPriceTable cache =
      new CachedPriceTable(
          regions -> {
            reads.add(List.copyOf(regions));
            return PriceTable.EMPTY;
          },
          clock);

  @Test
  void readsNothingUntilAsked() {
    assertEquals(List.of(), reads);
  }

  @Test
  void reusesTheTableForCoveredRegionsWithinAnHour() {
    cache.read(List.of("ap-south-1", "us-east-1"));
    cache.read(List.of("ap-south-1"));
    clock.advance(Duration.ofMinutes(59));
    cache.read(List.of("us-east-1", "ap-south-1"));

    assertEquals(1, reads.size());
  }

  @Test
  void rereadsForANewRegionOrAfterAnHour() {
    cache.read(List.of("ap-south-1"));
    cache.read(List.of("ap-south-1", "eu-west-1"));
    clock.advance(CachedPriceTable.MAX_AGE);
    cache.read(List.of("ap-south-1"));

    assertEquals(
        List.of(List.of("ap-south-1"), List.of("ap-south-1", "eu-west-1"), List.of("ap-south-1")),
        reads);
  }
}
