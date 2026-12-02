package com.burncheck.scanner.application.port;

import com.burncheck.scanner.domain.pricing.PriceTable;
import java.util.Collection;

/** Reads the compact price table for the regions a scan saw. */
public interface PriceTableReader {

  /** Every stored price for these regions; regions with no prices are simply absent. */
  PriceTable read(Collection<String> regions);
}
