package com.burncheck.scanner.domain.pricing;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * One Price List query, run once per region (the job adds {@code regionCode}), and how each product
 * it returns becomes a price table entry.
 *
 * @param service the price table service ({@code sk}) the entries belong to
 * @param serviceCode the Price List service code, e.g. AmazonEC2
 * @param filters exact-match attribute filters, not including the region
 * @param rule the key for a product, or empty to skip it
 */
public record PriceQuery(
    String service,
    String serviceCode,
    Map<String, String> filters,
    Function<PriceProduct, Optional<String>> rule) {

  public PriceQuery {
    Objects.requireNonNull(service);
    Objects.requireNonNull(serviceCode);
    filters = Map.copyOf(filters);
    Objects.requireNonNull(rule);
  }

  public Optional<String> keyFor(PriceProduct product) {
    return rule.apply(product);
  }
}
