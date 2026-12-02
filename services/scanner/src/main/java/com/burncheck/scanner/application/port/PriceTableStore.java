package com.burncheck.scanner.application.port;

import com.burncheck.common.money.UnitPrice;
import java.time.Instant;
import java.util.Map;

/** The compact price table on the {@code reference} table. */
public interface PriceTableStore extends PriceTableReader {

  /** Replaces one service's prices in one region. */
  void write(String region, String service, Map<String, UnitPrice> prices, Instant fetchedAt);
}
