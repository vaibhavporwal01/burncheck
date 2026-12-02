package com.burncheck.scanner.application.port;

import com.burncheck.common.money.UnitPrice;
import com.burncheck.scanner.domain.pricing.PriceTable;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;

/** The compact price table on the {@code reference} table. */
public interface PriceTableStore {

  /** Replaces one service's prices in one region. */
  void write(String region, String service, Map<String, UnitPrice> prices, Instant fetchedAt);

  /** Every stored price for these regions; regions with no prices are simply absent. */
  PriceTable read(Collection<String> regions);
}
