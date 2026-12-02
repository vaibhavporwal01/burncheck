package com.burncheck.scanner.domain.pricing;

import com.burncheck.common.money.UnitPrice;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** The prices a scan uses, by region, service and key. Missing prices are simply absent. */
public final class PriceTable {

  public static final PriceTable EMPTY = new PriceTable(Map.of());

  private final Map<String, Map<String, Map<String, UnitPrice>>> byRegion;

  private PriceTable(Map<String, Map<String, Map<String, UnitPrice>>> byRegion) {
    this.byRegion = byRegion;
  }

  public Optional<UnitPrice> get(String region, String service, String key) {
    return Optional.ofNullable(
        byRegion.getOrDefault(region, Map.of()).getOrDefault(service, Map.of()).get(key));
  }

  public boolean isEmpty() {
    return byRegion.isEmpty();
  }

  public static Builder builder() {
    return new Builder();
  }

  public static final class Builder {
    private final Map<String, Map<String, Map<String, UnitPrice>>> byRegion = new HashMap<>();

    public Builder put(String region, String service, Map<String, UnitPrice> prices) {
      byRegion.computeIfAbsent(region, r -> new HashMap<>()).put(service, Map.copyOf(prices));
      return this;
    }

    public Builder put(String region, String service, String key, UnitPrice price) {
      byRegion
          .computeIfAbsent(region, r -> new HashMap<>())
          .computeIfAbsent(service, s -> new HashMap<>())
          .put(key, price);
      return this;
    }

    public PriceTable build() {
      Map<String, Map<String, Map<String, UnitPrice>>> copy = new HashMap<>();
      byRegion.forEach((region, services) -> {
        Map<String, Map<String, UnitPrice>> s = new HashMap<>();
        services.forEach((service, prices) -> s.put(service, Map.copyOf(prices)));
        copy.put(region, Map.copyOf(s));
      });
      return new PriceTable(Map.copyOf(copy));
    }
  }
}
