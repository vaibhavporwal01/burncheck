package com.burncheck.scanner.application.port;

import com.burncheck.scanner.domain.pricing.PriceProduct;
import java.util.List;
import java.util.Map;

/** Reads list prices (the AWS Price List in production). */
public interface PriceSource {

  /**
   * Every on-demand product of {@code serviceCode} in {@code region} that matches {@code filters}
   * exactly, all pages.
   *
   * @throws RuntimeException when any page fails; the caller then keeps the previous prices
   */
  List<PriceProduct> products(String serviceCode, String region, Map<String, String> filters);
}
