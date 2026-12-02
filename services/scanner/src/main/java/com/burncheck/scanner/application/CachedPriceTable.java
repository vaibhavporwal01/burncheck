package com.burncheck.scanner.application;

import com.burncheck.scanner.application.port.PriceTableReader;
import com.burncheck.scanner.domain.pricing.PriceTable;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Objects;
import java.util.Set;

/**
 * Keeps the last price table read for up to {@link #MAX_AGE}, so back-to-back scans on a warm
 * Lambda read DynamoDB once. Prices change weekly, so an hour is never stale in practice. Nothing
 * is read until the first scan asks: never at SnapStart init, where the snapshot would freeze it.
 */
public final class CachedPriceTable implements PriceTableReader {

  static final Duration MAX_AGE = Duration.ofHours(1);

  private final PriceTableReader reader;
  private final Clock clock;
  private Set<String> regions = Set.of();
  private PriceTable table = PriceTable.EMPTY;
  private Instant readAt = Instant.MIN;

  public CachedPriceTable(PriceTableReader reader, Clock clock) {
    this.reader = Objects.requireNonNull(reader);
    this.clock = Objects.requireNonNull(clock);
  }

  @Override
  public synchronized PriceTable read(Collection<String> wanted) {
    Instant now = clock.instant();
    if (regions.containsAll(wanted) && now.isBefore(readAt.plus(MAX_AGE))) {
      return table;
    }
    PriceTable fresh = reader.read(wanted);
    regions = Set.copyOf(wanted);
    table = fresh;
    readAt = now;
    return fresh;
  }
}
